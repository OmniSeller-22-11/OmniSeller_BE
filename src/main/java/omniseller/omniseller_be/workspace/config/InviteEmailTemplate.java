package omniseller.omniseller_be.workspace.config;

import java.util.Map;

public record InviteEmailTemplate(String subject, String html, String text, Map<String, String> roles) {
}
