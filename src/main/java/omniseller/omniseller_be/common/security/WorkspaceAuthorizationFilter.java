package omniseller.omniseller_be.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import omniseller.omniseller_be.ai.repository.AiInteractionRepository;
import omniseller.omniseller_be.ai.repository.AiReminderRepository;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.common.service.FeatureGateService;
import omniseller.omniseller_be.workspace.entity.Membership;
import omniseller.omniseller_be.workspace.enums.MemberRole;
import omniseller.omniseller_be.workspace.enums.MemberStatus;
import omniseller.omniseller_be.workspace.enums.PermissionModule;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import omniseller.omniseller_be.workspace.repository.PermissionRepository;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
public class WorkspaceAuthorizationFilter extends OncePerRequestFilter {

    private final MembershipRepository membershipRepository;
    private final PermissionRepository permissionRepository;
    private final AiInteractionRepository aiInteractionRepository;
    private final AiReminderRepository aiReminderRepository;
    private final FeatureGateService featureGateService;
    private final ObjectMapper objectMapper;

    public WorkspaceAuthorizationFilter(MembershipRepository membershipRepository,
                                        PermissionRepository permissionRepository,
                                        AiInteractionRepository aiInteractionRepository,
                                        AiReminderRepository aiReminderRepository,
                                        FeatureGateService featureGateService,
                                        ObjectMapper objectMapper) {
        this.membershipRepository = membershipRepository;
        this.permissionRepository = permissionRepository;
        this.aiInteractionRepository = aiInteractionRepository;
        this.aiReminderRepository = aiReminderRepository;
        this.featureGateService = featureGateService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String[] path = request.getRequestURI().split("/");
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        JwtClaims claims = authentication != null && authentication.getPrincipal() instanceof JwtClaims jwtClaims
            ? jwtClaims
            : null;

        if (path.length >= 5 && "api".equals(path[1]) && "workspaces".equals(path[2])) {
            if (claims == null) {
                filterChain.doFilter(request, response);
                return;
            }
            if (!authorizeWorkspace(request, response, path, claims)) {
                return;
            }
        } else if (path.length >= 6 && "api".equals(path[1]) && "memberships".equals(path[2])
                && "ai".equals(path[4]) && "history".equals(path[5])) {
            if (claims == null) {
                filterChain.doFilter(request, response);
                return;
            }
            if (!authorizeMembershipHistory(response, path[3], claims)) {
                return;
            }
        } else if (path.length >= 4 && "api".equals(path[1]) && "ai".equals(path[2])
                && "interactions".equals(path[3])) {
            if (claims == null) {
                filterChain.doFilter(request, response);
                return;
            }
            if (path.length < 5 || !authorizeInteraction(response, path[4], claims, request.getMethod())) {
                return;
            }
        } else if (path.length >= 6 && "api".equals(path[1]) && "ai".equals(path[2])
                && "reminders".equals(path[3])) {
            if (claims == null) {
                filterChain.doFilter(request, response);
                return;
            }
            if (!authorizeReminder(response, path[4], claims)) {
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean authorizeWorkspace(HttpServletRequest request,
                                      HttpServletResponse response,
                                      String[] path,
                                      JwtClaims claims) throws IOException {
        UUID workspaceId;
        try {
            workspaceId = UUID.fromString(path[3]);
        } catch (IllegalArgumentException ex) {
            return true;
        }
        if (!workspaceId.equals(claims.workspaceId())) {
            return deny(response);
        }

        Membership membership = membershipRepository.findByWorkspaceIdAndUserId(workspaceId, claims.userId())
            .filter(value -> value.getStatus() == MemberStatus.ACTIVE)
            .orElse(null);
        if (membership == null) {
            return deny(response);
        }
        String featureCode = featureFor(path[4]);
        if (featureCode != null && !featureGateService.hasFeature(workspaceId, featureCode)) {
            return deny(response);
        }
        if (membership.getRole() == MemberRole.OWNER) {
            return true;
        }

        PermissionModule module = moduleFor(path[4]);
        boolean editing = !("GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod())
            || "OPTIONS".equals(request.getMethod()));
        boolean allowed = permissionRepository.findByMembershipIdAndModule(membership.getId(), module)
            .map(permission -> editing ? permission.isCanEdit() : permission.isCanView())
            .orElse(false);
        return allowed || deny(response);
    }

    private boolean authorizeMembershipHistory(HttpServletResponse response, String membershipId, JwtClaims claims)
            throws IOException {
        try {
            UUID requestedId = UUID.fromString(membershipId);
            Membership membership = membershipRepository.findByWorkspaceIdAndUserId(claims.workspaceId(), claims.userId())
                .filter(value -> value.getId().equals(requestedId))
                .filter(value -> value.getStatus() == MemberStatus.ACTIVE)
                .orElse(null);
            return membership != null && hasPermission(membership, PermissionModule.TASK_AI, false)
                || deny(response);
        } catch (IllegalArgumentException ex) {
            return deny(response);
        }
    }

    private boolean authorizeInteraction(HttpServletResponse response,
                                         String interactionId,
                                         JwtClaims claims,
                                         String method)
            throws IOException {
        try {
            UUID requestedId = UUID.fromString(interactionId);
            Membership membership = membershipRepository.findByWorkspaceIdAndUserId(claims.workspaceId(), claims.userId())
                .filter(value -> value.getStatus() == MemberStatus.ACTIVE)
                .orElse(null);
            boolean editing = !"GET".equals(method) && !"HEAD".equals(method) && !"OPTIONS".equals(method);
            return membership != null
                && hasPermission(membership, PermissionModule.TASK_AI, editing)
                && aiInteractionRepository.existsByIdAndMembershipId(requestedId, membership.getId())
                || deny(response);
        } catch (IllegalArgumentException ex) {
            return deny(response);
        }
    }

    private boolean authorizeReminder(HttpServletResponse response, String reminderId, JwtClaims claims)
            throws IOException {
        try {
            UUID requestedId = UUID.fromString(reminderId);
            Membership membership = membershipRepository.findByWorkspaceIdAndUserId(claims.workspaceId(), claims.userId())
                .filter(value -> value.getStatus() == MemberStatus.ACTIVE)
                .orElse(null);
            if (membership == null) {
                return deny(response);
            }
            if (membership.getRole() == MemberRole.OWNER) {
                return aiReminderRepository.existsByIdAndWorkspaceId(requestedId, claims.workspaceId())
                    || deny(response);
            }
            boolean canEditAi = permissionRepository.findByMembershipIdAndModule(membership.getId(), PermissionModule.TASK_AI)
                .map(permission -> permission.isCanEdit())
                .orElse(false);
            return canEditAi && aiReminderRepository.existsByIdAndWorkspaceId(requestedId, claims.workspaceId())
                || deny(response);
        } catch (IllegalArgumentException ex) {
            return deny(response);
        }
    }

    private boolean hasPermission(Membership membership, PermissionModule module, boolean editing) {
        return membership.getRole() == MemberRole.OWNER
            || permissionRepository.findByMembershipIdAndModule(membership.getId(), module)
                .map(permission -> editing ? permission.isCanEdit() : permission.isCanView())
                .orElse(false);
    }

    private PermissionModule moduleFor(String route) {
        return switch (route) {
            case "shops" -> PermissionModule.SHOP;
            case "ai" -> PermissionModule.TASK_AI;
            case "members", "subscription", "audit-log" -> PermissionModule.SETTINGS;
            default -> PermissionModule.PRODUCT;
        };
    }

    private String featureFor(String route) {
        return switch (route) {
            case "products" -> "product";
            case "cost-profiles" -> "pricing";
            case "ad-campaigns" -> "ads";
            case "promotions" -> "promotion";
            case "content-checks" -> "content_check";
            case "orders" -> "report";
            default -> null;
        };
    }

    private boolean deny(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(),
            ApiResponse.error(403, "Forbidden", "Access denied", null));
        return false;
    }
}
