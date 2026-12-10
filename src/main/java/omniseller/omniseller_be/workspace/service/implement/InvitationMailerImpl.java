package omniseller.omniseller_be.workspace.service.implement;

import omniseller.omniseller_be.common.mail.MailMessage;
import omniseller.omniseller_be.common.service.MailService;
import omniseller.omniseller_be.workspace.config.InviteEmailTemplate;
import omniseller.omniseller_be.workspace.service.InvitationMailer;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;

@Service
public class InvitationMailerImpl implements InvitationMailer {

    private static final DateTimeFormatter EXPIRES = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")
        .withZone(ZoneId.of("Asia/Ho_Chi_Minh"));

    private final MailService mailService;
    private final InviteEmailTemplate template;

    public InvitationMailerImpl(MailService mailService, InviteEmailTemplate template) {
        this.mailService = mailService;
        this.template = template;
    }

    @Override
    public boolean send(String email, String inviterName, String workspaceName, String role, String link,
                        Instant expiresAt, String idempotencyKey) {
        Map<String, String> values = Map.of(
            "inviter", inviterName == null || inviterName.isBlank() ? "Chủ workspace" : inviterName,
            "workspace", workspaceName == null ? "" : workspaceName,
            "role", template.roles().getOrDefault(role, role),
            "link", link,
            "expires", expiresAt == null ? "" : EXPIRES.format(expiresAt));
        return mailService.send(new MailMessage(email, fill(template.subject(), values, false),
            fill(template.html(), values, true), fill(template.text(), values, false), idempotencyKey));
    }

    private static String fill(String text, Map<String, String> values, boolean html) {
        String result = text;
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String value = html ? HtmlUtils.htmlEscape(entry.getValue(), "UTF-8") : entry.getValue();
            result = result.replace("{{" + entry.getKey() + "}}", value);
        }
        return result;
    }
}
