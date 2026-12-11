package omniseller.omniseller_be.workspace;

import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.security.WorkspaceAccessHolder;
import omniseller.omniseller_be.common.service.PermissionEvaluatorImpl;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.enums.OnboardingStep;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import omniseller.omniseller_be.workspace.service.implement.OnboardingServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OnboardingServiceTest {

    private static final UUID WORKSPACE_ID = UUID.randomUUID();

    private final WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
    private final OnboardingServiceImpl service = new OnboardingServiceImpl(workspaces, new PermissionEvaluatorImpl());

    @AfterEach
    void clear() {
        WorkspaceAccessHolder.clear();
    }

    @Test
    void stepsOnlyMoveForward() {
        Workspace workspace = workspace(OnboardingStep.CONNECT);
        AccessFixtures.owner(WORKSPACE_ID, UUID.randomUUID());

        assertEquals(OnboardingStep.HEALTH, service.advance(WORKSPACE_ID, OnboardingStep.HEALTH));
        assertEquals(OnboardingStep.HEALTH, workspace.getOnboardingStep());
        assertEquals(OnboardingStep.HEALTH, service.advance(WORKSPACE_ID, OnboardingStep.CONNECT));
        assertEquals(OnboardingStep.DONE, service.advance(WORKSPACE_ID, OnboardingStep.DONE));
    }

    @Test
    void workspacesFromBeforeOnboardingStayDone() {
        workspace(null);
        AccessFixtures.owner(WORKSPACE_ID, UUID.randomUUID());

        assertEquals(OnboardingStep.DONE, service.advance(WORKSPACE_ID, OnboardingStep.CONNECT));
        verify(workspaces, never()).save(any());
    }

    @Test
    void staffCannotMoveTheOwnersSetup() {
        workspace(OnboardingStep.PLAN);
        AccessFixtures.staff(WORKSPACE_ID, UUID.randomUUID(), Set.of(), Map.of());

        assertThrows(ForbiddenException.class, () -> service.advance(WORKSPACE_ID, OnboardingStep.CONNECT));
    }

    private Workspace workspace(OnboardingStep step) {
        Workspace workspace = new Workspace();
        workspace.setId(WORKSPACE_ID);
        workspace.setOnboardingStep(step);
        when(workspaces.findById(WORKSPACE_ID)).thenReturn(Optional.of(workspace));
        return workspace;
    }
}
