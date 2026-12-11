package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.AiTestFixtures;
import omniseller.omniseller_be.ai.config.AiBudgetProperties;
import omniseller.omniseller_be.ai.config.AiConfig;
import omniseller.omniseller_be.ai.dto.cost.AiCostReport;
import omniseller.omniseller_be.ai.dto.gateway.AiGatewayResult;
import omniseller.omniseller_be.ai.dto.gateway.AiUsage;
import omniseller.omniseller_be.ai.entity.AiSystemUsage;
import omniseller.omniseller_be.ai.repository.AiSystemUsageRepository;
import omniseller.omniseller_be.common.mail.MailMessage;
import omniseller.omniseller_be.common.service.MailService;
import omniseller.omniseller_be.common.service.PlatformAdminService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiCostServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-12-11T03:00:00Z");
    private static final Instant TODAY_START = Instant.parse("2026-12-10T17:00:00Z");
    private static final Instant MONTH_START = Instant.parse("2026-11-30T17:00:00Z");

    private final AiSystemUsageRepository repository = mock(AiSystemUsageRepository.class);
    private final PlatformAdminService admins = mock(PlatformAdminService.class);
    private final MailService mail = mock(MailService.class);
    private final AiCostServiceImpl service = new AiCostServiceImpl(repository,
        new AiBudgetProperties(true, new BigDecimal("5"), new BigDecimal("100"), new BigDecimal("0.8"),
            "Asia/Ho_Chi_Minh", 10, "https://app.2211.vn"),
        AiTestFixtures.properties("openai", "key", "http://localhost", false, null), admins, mail,
        AiConfig.loadBudgetEmail(AiTestFixtures.OBJECT_MAPPER), Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void reportFillsEmptyDaysAndAddsBackgroundAnswersToTheCost() {
        UUID workspace = UUID.randomUUID();
        when(repository.dailyCosts(Instant.parse("2026-12-08T17:00:00Z"), "Asia/Ho_Chi_Minh")).thenReturn(List.of(
            new Object[] {Date.valueOf(LocalDate.of(2026, 12, 9)), new BigDecimal("1.20"), 40L, 10L, 2L, 9000L, 0L},
            new Object[] {LocalDate.of(2026, 12, 11), new BigDecimal("0.80"), 20L, 5L, 0L, 6000L, 4L}));
        when(repository.topWorkspaces(any(), eq(10))).thenReturn(List.<Object[]>of(
            new Object[] {workspace, "Shop Mẹ Bỉm", new BigDecimal("1.5"), 45L, 3L}));
        when(repository.latencyP95(any())).thenReturn(4321.6);
        when(repository.spentSince(TODAY_START)).thenReturn(new BigDecimal("4.20"));
        when(repository.spentSince(MONTH_START)).thenReturn(new BigDecimal("30"));

        AiCostReport report = service.report(3);

        assertEquals(3, report.daily().size());
        assertEquals(LocalDate.of(2026, 12, 10), report.daily().get(1).day());
        assertEquals(0, report.daily().get(1).requests());
        assertEquals(new BigDecimal("2.00"), report.totalCostUsd());
        assertEquals(60, report.requests());
        assertEquals(4, report.background());
        assertEquals(new BigDecimal("25.0"), report.cachedPct());
        assertEquals(new BigDecimal("0.031250"), report.costPerRequestUsd());
        assertEquals(4322L, report.latencyP95Ms());
        assertEquals("warn", report.today().status());
        assertEquals(new BigDecimal("84.0"), report.today().ratioPct());
        assertEquals("ok", report.month().status());
        assertEquals("Shop Mẹ Bỉm", report.topWorkspaces().get(0).workspaceName());
        assertEquals("gpt-6-luna", report.model());
    }

    @Test
    void budgetAlertGoesOutOncePerPeriodAndLevel() {
        when(repository.spentSince(TODAY_START)).thenReturn(new BigDecimal("5.40"));
        when(repository.spentSince(MONTH_START)).thenReturn(new BigDecimal("20"));
        when(repository.claimAlert(eq("day_over"), eq("2026-12-11"), any(), eq(NOW))).thenReturn(1, 0);
        when(admins.adminEmails()).thenReturn(List.of("phat@2211.vn"));
        when(mail.configured()).thenReturn(true);
        when(mail.send(any())).thenReturn(true);

        assertEquals(1, service.checkBudget());
        assertEquals(0, service.checkBudget());

        ArgumentCaptor<MailMessage> sent = ArgumentCaptor.forClass(MailMessage.class);
        verify(mail, times(1)).send(sent.capture());
        assertEquals("Chi phí AI hôm nay đã vượt ngân sách: 5.40/5.00 USD", sent.getValue().subject());
        assertTrue(sent.getValue().text().contains("https://app.2211.vn/admin/ai-costs"));
        verify(repository, never()).claimAlert(eq("month_warn"), anyString(), any(), any());
    }

    @Test
    void backgroundAnswersAreRecordedOnlyWhenTheyCostSomething() {
        AiGatewayResult paid = new AiGatewayResult(null, "openai", "gpt-6-luna", "v1", false, false, 1, List.of(),
            new AiUsage(800, 300, 0, 2100, new BigDecimal("0.000230")));
        AiGatewayResult free = new AiGatewayResult(null, "openai", "gpt-6-luna", "v1", true, false, 0, List.of(),
            AiUsage.NONE);
        UUID workspace = UUID.randomUUID();

        service.recordBackground(workspace, "prepare", paid);
        service.recordBackground(workspace, "prepare", free);

        ArgumentCaptor<AiSystemUsage> saved = ArgumentCaptor.forClass(AiSystemUsage.class);
        verify(repository, times(1)).save(saved.capture());
        assertEquals(workspace, saved.getValue().getWorkspaceId());
        assertEquals(1100, saved.getValue().getPromptTokens() + saved.getValue().getCompletionTokens());
        assertEquals(new BigDecimal("0.000230"), saved.getValue().getCostUsd());
        assertNull(saved.getValue().getId());
    }
}
