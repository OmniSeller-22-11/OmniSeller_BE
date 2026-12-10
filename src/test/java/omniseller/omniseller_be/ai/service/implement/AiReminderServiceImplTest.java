package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.entity.AiReminder;
import omniseller.omniseller_be.ai.enums.ReminderStatus;
import omniseller.omniseller_be.ai.dto.response.AiReminderResponse;
import omniseller.omniseller_be.ai.mapper.AiReminderMapper;
import omniseller.omniseller_be.ai.mapper.AiReminderMapperImpl;
import omniseller.omniseller_be.ai.radar.RadarFixtures;
import omniseller.omniseller_be.ai.repository.AiReminderRepository;
import omniseller.omniseller_be.ai.service.RadarService;
import omniseller.omniseller_be.common.exception.BadRequestException;
import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.workspace.AccessFixtures;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static omniseller.omniseller_be.ai.radar.RadarFixtures.NOW;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.SHOP_A;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.SHOP_B;
import static omniseller.omniseller_be.ai.radar.RadarFixtures.WORKSPACE_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AiReminderServiceImplTest {

    private final AiReminderRepository repository = mock(AiReminderRepository.class);
    private final AiReminderMapper mapper = new AiReminderMapperImpl();

    @AfterEach
    void clear() {
        WorkspaceAccessHolder.clear();
    }

    @Test
    void cardsSayWhetherAnAiAnswerIsStillReady() {
        AiReminder ready = card(ReminderStatus.OPEN, null);
        ready.setPreparedUntil(NOW.plus(Duration.ofHours(2)));
        AiReminder expired = card(ReminderStatus.OPEN, null);
        expired.setPreparedUntil(NOW.minusSeconds(1));
        AiReminder never = card(ReminderStatus.OPEN, null);
        when(repository.findRanked(WORKSPACE_ID, ReminderStatus.OPEN)).thenReturn(List.of(ready, expired, never));

        List<AiReminderResponse> cards = service().getActiveReminders(WORKSPACE_ID);

        assertTrue(cards.get(0).prepared());
        assertFalse(cards.get(1).prepared());
        assertFalse(cards.get(2).prepared());
    }

    @Test
    void snoozeAcceptsOnlyTheOfferedDays() {
        AiReminder card = card(ReminderStatus.OPEN, null);
        when(repository.findById(card.getId())).thenReturn(Optional.of(card));
        when(repository.save(any(AiReminder.class))).thenAnswer(call -> call.getArgument(0));

        assertThrows(BadRequestException.class, () -> service().snoozeReminder(card.getId(), 2));
        service().snoozeReminder(card.getId(), 3);

        assertEquals(ReminderStatus.SNOOZED, card.getStatus());
        assertEquals(NOW.plus(Duration.ofDays(3)), card.getSnoozedUntil());
    }

    @Test
    void scopedStaffSeeOnlyCardsOfTheirShops() {
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(SHOP_A), Map.of());
        AiReminder mine = card(ReminderStatus.OPEN, SHOP_A);
        AiReminder other = card(ReminderStatus.OPEN, SHOP_B);
        AiReminder general = card(ReminderStatus.OPEN, null);
        when(repository.findRanked(WORKSPACE_ID, ReminderStatus.OPEN)).thenReturn(List.of(mine, other, general));

        assertEquals(2, service().getActiveReminders(WORKSPACE_ID).size());
        when(repository.findById(other.getId())).thenReturn(Optional.of(other));
        assertThrows(ForbiddenException.class, () -> service().dismissReminder(other.getId()));
    }

    private static AiReminder card(ReminderStatus status, UUID shopId) {
        AiReminder card = new AiReminder();
        card.setId(UUID.randomUUID());
        card.setStatus(status);
        card.setShopId(shopId);
        return card;
    }

    private AiReminderServiceImpl service() {
        return new AiReminderServiceImpl(repository, mapper, mock(RadarService.class), new PermissionEvaluatorImpl(),
            RadarFixtures.properties(), Clock.fixed(NOW, ZoneOffset.UTC));
    }
}
