package omniseller.omniseller_be.shop.importer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class StatusMatcher {

    private final List<Map.Entry<String, List<String>>> rules;

    public StatusMatcher(Map<String, List<String>> statuses) {
        List<Map.Entry<String, List<String>>> prepared = new ArrayList<>();
        statuses.forEach((status, keywords) -> prepared.add(Map.entry(status,
            keywords.stream().map(keyword -> " " + ImportText.words(keyword) + " ").toList())));
        this.rules = List.copyOf(prepared);
    }

    public Optional<String> match(String raw) {
        String text = " " + ImportText.words(raw) + " ";
        if (text.isBlank()) {
            return Optional.empty();
        }
        for (Map.Entry<String, List<String>> rule : rules) {
            for (String keyword : rule.getValue()) {
                if (text.contains(keyword)) {
                    return Optional.of(rule.getKey());
                }
            }
        }
        return Optional.empty();
    }
}
