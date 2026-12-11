package omniseller.omniseller_be.shop.config;

import java.util.Map;

public record SyncFailureEmailTemplate(
    String subject,
    String html,
    String text,
    Map<String, String> jobs,
    Map<String, String> fileJobs,
    Map<String, String> channels
) {
}
