package omniseller.omniseller_be.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import omniseller.omniseller_be.ai.repository.AiInteractionRepository;
import omniseller.omniseller_be.ai.repository.AiReminderRepository;
import omniseller.omniseller_be.common.dto.ApiResponse;
import omniseller.omniseller_be.workspace.entity.Membership;
import omniseller.omniseller_be.workspace.enums.MemberRole;
import omniseller.omniseller_be.workspace.enums.MemberStatus;
import omniseller.omniseller_be.workspace.enums.PermissionModule;
import omniseller.omniseller_be.workspace.entity.MembershipShop;
import omniseller.omniseller_be.workspace.entity.Permission;
import omniseller.omniseller_be.workspace.repository.MembershipRepository;
import omniseller.omniseller_be.workspace.repository.MembershipShopRepository;
import omniseller.omniseller_be.workspace.repository.PermissionRepository;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
public class WorkspaceAuthorizationFilter extends OncePerRequestFilter {

    private static final String SHOPS_ROUTE = "shops";
    private static final String SHOP_PARAM = "shopId";
    private static final String FORWARDED_HEADER = "X-Forwarded-For";
    private static final int MAX_IP_LENGTH = 45;

    private final MembershipRepository membershipRepository;
    private final PermissionRepository permissionRepository;
    private final AiInteractionRepository aiInteractionRepository;
    private final AiReminderRepository aiReminderRepository;
    private final MembershipShopRepository membershipShopRepository;
    private final ObjectMapper objectMapper;

    public WorkspaceAuthorizationFilter(MembershipRepository membershipRepository,
                                        PermissionRepository permissionRepository,
                                        AiInteractionRepository aiInteractionRepository,
                                        AiReminderRepository aiReminderRepository,
                                        MembershipShopRepository membershipShopRepository,
                                        ObjectMapper objectMapper) {
        this.membershipRepository = membershipRepository;
        this.permissionRepository = permissionRepository;
        this.aiInteractionRepository = aiInteractionRepository;
        this.aiReminderRepository = aiReminderRepository;
        this.membershipShopRepository = membershipShopRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            authorizeAndContinue(request, response, filterChain);
        } finally {
            WorkspaceAccessHolder.clear();
        }
    }

    private void authorizeAndContinue(HttpServletRequest request, HttpServletResponse response,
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
        WorkspaceAccess access = access(workspaceId, membership, request);
        WorkspaceAccessHolder.set(access);
        if (access.owner()) {
            return true;
        }

        PermissionModule module = moduleFor(path[4]);
        boolean editing = !("GET".equals(request.getMethod()) || "HEAD".equals(request.getMethod())
            || "OPTIONS".equals(request.getMethod()));
        if (!access.can(module, editing)) {
            return deny(response);
        }
        UUID pathShop = SHOPS_ROUTE.equals(path[4]) && path.length >= 6 ? uuid(path[5]) : null;
        UUID queryShop = uuid(request.getParameter(SHOP_PARAM));
        return (pathShop == null || access.canSeeShop(pathShop)) && (queryShop == null || access.canSeeShop(queryShop))
            || deny(response);
    }

    private WorkspaceAccess access(UUID workspaceId, Membership membership, HttpServletRequest request) {
        Map<PermissionModule, WorkspaceAccess.Grant> grants = new EnumMap<>(PermissionModule.class);
        Set<UUID> shops = new HashSet<>();
        if (membership.getRole() != MemberRole.OWNER) {
            for (Permission permission : permissionRepository.findByMembershipId(membership.getId())) {
                grants.put(permission.getModule(), new WorkspaceAccess.Grant(permission.isCanView(), permission.isCanEdit()));
            }
            if (!membership.isAllShops()) {
                membershipShopRepository.findByMembershipId(membership.getId()).stream()
                    .map(MembershipShop::getShopId)
                    .forEach(shops::add);
            }
        }
        return new WorkspaceAccess(workspaceId, membership.getId(), membership.getRole(), grants,
            membership.isAllShops(), Set.copyOf(shops), clientIp(request));
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader(FORWARDED_HEADER);
        String ip = forwarded != null && !forwarded.isBlank() ? forwarded.split(",")[0].trim() : request.getRemoteAddr();
        return ip != null && ip.length() > MAX_IP_LENGTH ? ip.substring(0, MAX_IP_LENGTH) : ip;
    }

    private static UUID uuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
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

    static PermissionModule moduleFor(String route) {
        return switch (route) {
            case "shops" -> PermissionModule.SHOP;
            case "ai" -> PermissionModule.TASK_AI;
            case "pricing", "cost-profiles" -> PermissionModule.PRICE;
            case "ad-campaigns" -> PermissionModule.ADS;
            case "promotions" -> PermissionModule.PROMOTION;
            case "orders" -> PermissionModule.REPORT;
            case "members", "subscription", "audit-log", "billing", "onboarding" -> PermissionModule.SETTINGS;
            case "usage" -> PermissionModule.TASK_AI;
            default -> PermissionModule.PRODUCT;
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
