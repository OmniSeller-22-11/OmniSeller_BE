package omniseller.omniseller_be.workspace.service.implement;

import omniseller.omniseller_be.common.exception.ForbiddenException;
import omniseller.omniseller_be.common.exception.NotFoundException;
import omniseller.omniseller_be.common.security.WorkspaceAccess;
import omniseller.omniseller_be.common.service.PermissionEvaluator;
import omniseller.omniseller_be.workspace.entity.Workspace;
import omniseller.omniseller_be.workspace.enums.OnboardingStep;
import omniseller.omniseller_be.workspace.repository.WorkspaceRepository;
import omniseller.omniseller_be.workspace.service.OnboardingService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
public class OnboardingServiceImpl implements OnboardingService {

    private final WorkspaceRepository workspaceRepository;
    private final PermissionEvaluator permissionEvaluator;

    public OnboardingServiceImpl(WorkspaceRepository workspaceRepository, PermissionEvaluator permissionEvaluator) {
        this.workspaceRepository = workspaceRepository;
        this.permissionEvaluator = permissionEvaluator;
    }

    @Override
    public OnboardingStep advance(UUID workspaceId, OnboardingStep step) {
        if (!permissionEvaluator.current().map(WorkspaceAccess::owner).orElse(false)) {
            throw new ForbiddenException("Chỉ chủ workspace mới thiết lập ban đầu");
        }
        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new NotFoundException("Workspace not found"));
        OnboardingStep current = workspace.getOnboardingStep() == null ? OnboardingStep.DONE
            : workspace.getOnboardingStep();
        if (step.ordinal() > current.ordinal()) {
            workspace.setOnboardingStep(step);
            workspaceRepository.save(workspace);
            return step;
        }
        return current;
    }
}
