package omniseller.omniseller_be.workspace.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.workspace.enums.MemberRole;
import omniseller.omniseller_be.workspace.enums.PermissionModule;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

@Configuration
@EnableConfigurationProperties(WorkspaceProperties.class)
public class WorkspaceConfig {

    private static final String ROLE_TEMPLATES = "workspace/role-templates.json";
    private static final String INVITE_EMAIL = "workspace/invite-email.json";

    @Bean
    public RoleTemplates roleTemplates(ObjectMapper objectMapper) {
        return load(objectMapper);
    }

    @Bean
    public InviteEmailTemplate inviteEmailTemplate(ObjectMapper objectMapper) {
        return loadInviteEmail(objectMapper);
    }

    public static InviteEmailTemplate loadInviteEmail(ObjectMapper objectMapper) {
        try (InputStream input = new ClassPathResource(INVITE_EMAIL).getInputStream()) {
            return objectMapper.readValue(input, InviteEmailTemplate.class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static RoleTemplates load(ObjectMapper objectMapper) {
        try (InputStream input = new ClassPathResource(ROLE_TEMPLATES).getInputStream()) {
            Map<String, Map<String, RoleTemplates.Grant>> raw = objectMapper.readValue(input, new TypeReference<>() {
            });
            Map<MemberRole, Map<PermissionModule, RoleTemplates.Grant>> roles = new EnumMap<>(MemberRole.class);
            raw.forEach((role, grants) -> {
                Map<PermissionModule, RoleTemplates.Grant> modules = new EnumMap<>(PermissionModule.class);
                grants.forEach((module, grant) -> modules.put(PermissionModule.valueOf(module.toUpperCase(Locale.ROOT)),
                    grant));
                roles.put(MemberRole.valueOf(role.toUpperCase(Locale.ROOT)), modules);
            });
            return new RoleTemplates(roles);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
