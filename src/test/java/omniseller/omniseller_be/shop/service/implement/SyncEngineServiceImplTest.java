package omniseller.omniseller_be.shop.service.implement;

import omniseller.omniseller_be.shop.SyncTestFixtures;
import omniseller.omniseller_be.shop.connector.ChannelConnector;
import omniseller.omniseller_be.shop.connector.SyncJobContext;
import omniseller.omniseller_be.shop.connector.SyncJobDescriptor;
import omniseller.omniseller_be.shop.connector.SyncOutcome;
import omniseller.omniseller_be.shop.connector.SyncPermanentException;
import omniseller.omniseller_be.shop.connector.SyncReconnectRequiredException;
import omniseller.omniseller_be.shop.enums.Channel;
import omniseller.omniseller_be.shop.enums.ConnectionStatus;
import omniseller.omniseller_be.shop.enums.SyncJobType;
import omniseller.omniseller_be.shop.enums.SyncSource;
import omniseller.omniseller_be.shop.importer.SyncRowError;
import omniseller.omniseller_be.shop.repository.SyncJobQueueRepository;
import omniseller.omniseller_be.shop.service.SyncJobStateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SyncEngineServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-10T02:00:00Z");

    private SyncJobQueueRepository queue;
    private SyncJobStateService state;
    private ChannelConnector connector;
    private SyncEngineServiceImpl engine;

    @BeforeEach
    void setUp() {
        queue = mock(SyncJobQueueRepository.class);
        state = mock(SyncJobStateService.class);
        connector = mock(ChannelConnector.class);
        engine = new SyncEngineServiceImpl(queue, state, List.of(connector), SyncTestFixtures.properties(),
            Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void failsWithoutTouchingShopWhenNoConnectorSupportsTheJob() {
        SyncJobDescriptor job = job(SyncSource.API, 1);
        when(connector.supports(any(), any(), any())).thenReturn(false);

        engine.execute(job);

        verify(state).fail(eq(job), contains("Nhập file"), eq(List.of()), eq(0), isNull());
        verify(state, never()).markShopSyncing(any());
    }

    @Test
    void completesApiJobAndForwardsProgress() {
        SyncJobDescriptor job = job(SyncSource.API, 1);
        SyncOutcome outcome = new SyncOutcome(10, 9, 1, List.of(new SyncRowError(4, "lỗi")), null);
        when(connector.supports(SyncSource.API, Channel.SHOPEE, SyncJobType.ORDER)).thenReturn(true);
        when(connector.run(any())).thenAnswer(invocation -> {
            invocation.getArgument(0, SyncJobContext.class)
                .progress().onProgress(10, 5, 1);
            return outcome;
        });

        engine.execute(job);

        verify(state).markShopSyncing(job);
        verify(state).recordProgress(job.jobId(), 10, 5, 1);
        verify(state).complete(job, outcome);
    }

    @ParameterizedTest
    @CsvSource({"1,1", "2,5", "3,15"})
    void schedulesRetryWithBackoffForTransientFailures(int attempt, int delayMinutes) {
        SyncJobDescriptor job = job(SyncSource.FILE, attempt);
        when(connector.supports(any(), any(), any())).thenReturn(true);
        when(connector.run(any())).thenThrow(new IllegalStateException("db timeout"));

        engine.execute(job);

        verify(state).scheduleRetry(eq(job), eq(NOW.plusSeconds(delayMinutes * 60L)),
            contains(delayMinutes + " phút"));
        verify(state, never()).fail(any(), anyString(), any(), anyInt(), any());
    }

    @Test
    void marksApiShopAsSyncErrorWhenRetriesAreExhausted() {
        SyncJobDescriptor job = job(SyncSource.API, 4);
        when(connector.supports(any(), any(), any())).thenReturn(true);
        when(connector.run(any())).thenThrow(new IllegalStateException("db timeout"));

        engine.execute(job);

        verify(state).fail(eq(job), contains("4 lần"), eq(List.of()), eq(0), eq(ConnectionStatus.SYNC_ERROR));
    }

    @Test
    void leavesShopStatusAloneWhenFileImportExhaustsRetries() {
        SyncJobDescriptor job = job(SyncSource.FILE, 4);
        when(connector.supports(any(), any(), any())).thenReturn(true);
        when(connector.run(any())).thenThrow(new IllegalStateException("db timeout"));

        engine.execute(job);

        verify(state).fail(eq(job), anyString(), eq(List.of()), eq(0), isNull());
        verify(state, never()).markShopSyncing(any());
    }

    @Test
    void requestsReconnectWithoutRetrying() {
        SyncJobDescriptor job = job(SyncSource.API, 1);
        when(connector.supports(any(), any(), any())).thenReturn(true);
        when(connector.run(any())).thenThrow(new SyncReconnectRequiredException("Token hết hạn"));

        engine.execute(job);

        verify(state).fail(job, "Token hết hạn", List.of(), 0, ConnectionStatus.NEEDS_RECONNECT);
        verify(state, never()).scheduleRetry(any(), any(), anyString());
    }

    @Test
    void storesRowErrorsForPermanentFailures() {
        SyncJobDescriptor job = job(SyncSource.FILE, 1);
        List<SyncRowError> errors = List.of(new SyncRowError(3, "Thiếu mã đơn hàng"));
        when(connector.supports(any(), any(), any())).thenReturn(true);
        when(connector.run(any())).thenThrow(new SyncPermanentException("Không nhập được dòng nào", errors, 7));

        engine.execute(job);

        verify(state).fail(job, "Không nhập được dòng nào", errors, 7, null);
    }

    @Test
    void runsClaimedJobsUntilQueueIsEmpty() {
        SyncJobDescriptor first = job(SyncSource.FILE, 1);
        when(queue.claimNextDue()).thenReturn(Optional.of(1L), Optional.of(2L), Optional.empty());
        when(state.load(anyLong())).thenReturn(Optional.of(first));
        when(connector.supports(any(), any(), any())).thenReturn(true);
        when(connector.run(any())).thenReturn(new SyncOutcome(1, 1, 0, List.of(), null));

        int executed = engine.runDueJobs();

        assertThat(executed).isEqualTo(2);
        verify(state, times(2)).complete(eq(first), any());
    }

    @Test
    void stopsAtBatchSize() {
        when(queue.claimNextDue()).thenReturn(Optional.of(1L));
        when(state.load(anyLong())).thenReturn(Optional.empty());

        assertThat(engine.runDueJobs()).isEqualTo(5);
    }

    @Test
    void reschedulesJobsWhoseHeartbeatStopped() {
        SyncJobDescriptor stale = job(SyncSource.FILE, 2);
        when(state.findStaleRunning(NOW.minusSeconds(15 * 60L))).thenReturn(List.of(stale));

        int recovered = engine.recoverStaleJobs();

        assertThat(recovered).isEqualTo(1);
        verify(state).scheduleRetry(eq(stale), eq(NOW.plusSeconds(5 * 60L)), anyString());
    }

    private static SyncJobDescriptor job(SyncSource source, int attempts) {
        return new SyncJobDescriptor(42L, UUID.randomUUID(), UUID.randomUUID(), Channel.SHOPEE, SyncJobType.ORDER,
            source, attempts);
    }
}
