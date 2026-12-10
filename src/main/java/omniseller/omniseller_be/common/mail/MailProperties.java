package omniseller.omniseller_be.common.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.mail")
public record MailProperties(
    String provider,
    String apiKey,
    String fromEmail,
    String fromName,
    String resendUrl,
    String brevoUrl,
    int timeoutSeconds
) {

    public static final String RESEND = "resend";
    public static final String BREVO = "brevo";

    public boolean configured() {
        return (RESEND.equals(provider) || BREVO.equals(provider))
            && apiKey != null && !apiKey.isBlank() && fromEmail != null && !fromEmail.isBlank();
    }
}
