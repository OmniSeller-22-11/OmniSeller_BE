package omniseller.omniseller_be.common.mail;

public record MailMessage(
    String to,
    String subject,
    String html,
    String text,
    String idempotencyKey
) {
}
