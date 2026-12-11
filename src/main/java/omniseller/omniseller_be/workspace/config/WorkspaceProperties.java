package omniseller.omniseller_be.workspace.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.workspace")
public record WorkspaceProperties(
    String frontendUrl,
    int inviteTtlDays,
    int minPasswordLength
) {
}
