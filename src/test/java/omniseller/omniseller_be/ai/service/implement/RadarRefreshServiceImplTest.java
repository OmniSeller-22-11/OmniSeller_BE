package omniseller.omniseller_be.ai.service.implement;

import omniseller.omniseller_be.ai.service.AiReminderService;
import omniseller.omniseller_be.ai.service.ReminderAnswerService;
import omniseller.omniseller_be.common.event.WorkspaceDataChangedEvent;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RadarRefreshServiceImplTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();

    private final AiReminderService reminders = mock(AiReminderService.class);
    private final ReminderAnswerService answers = mock(ReminderAnswerService.class);
    private final RadarRefreshServiceImpl service = new RadarRefreshServiceImpl(reminders, answers);

    @Test
    void newImportedDataRescansThenPreparesAnswers() {
        service.onDataChanged(new WorkspaceDataChangedEvent(WORKSPACE_ID, UUID.randomUUID()));

        InOrder order = inOrder(reminders, answers);
        order.verify(reminders).scanAndCreateReminders(WORKSPACE_ID);
        order.verify(answers).prepare(WORKSPACE_ID);
    }

    @Test
    void manualRescanOnlyPreparesBecauseTheScanAlreadyRan() {
        service.prepareLater(WORKSPACE_ID);

        verify(reminders, never()).scanAndCreateReminders(WORKSPACE_ID);
        verify(answers).prepare(WORKSPACE_ID);
    }

    @Test
    void aRefreshArrivingMidRunIsQueuedOnceInsteadOfRunningInParallel() {
        AtomicBoolean nested = new AtomicBoolean(false);
        doAnswer(call -> {
            if (nested.compareAndSet(false, true)) {
                service.refresh(WORKSPACE_ID, true);
                service.refresh(WORKSPACE_ID, false);
            }
            return 0;
        }).when(answers).prepare(WORKSPACE_ID);

        service.refresh(WORKSPACE_ID, false);

        verify(reminders, times(1)).scanAndCreateReminders(WORKSPACE_ID);
        verify(answers, times(2)).prepare(WORKSPACE_ID);
    }

    @Test
    void aFailedScanStillPreparesTheCardsThatExist() {
        when(reminders.scanAndCreateReminders(WORKSPACE_ID)).thenThrow(new IllegalStateException("db busy"));

        service.onDataChanged(new WorkspaceDataChangedEvent(WORKSPACE_ID, null));

        verify(answers).prepare(WORKSPACE_ID);
    }
}
