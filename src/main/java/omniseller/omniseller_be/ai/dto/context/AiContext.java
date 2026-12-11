package omniseller.omniseller_be.ai.dto.context;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public record AiContext(
    String template,
    String screen,
    @JsonProperty("context_label") String contextLabel,
    @JsonProperty("selected_text") String selectedText,
    String question,
    Map<String, Map<String, Object>> objects,
    List<AiFact> facts,
    @JsonProperty("rule_hits") List<AiRuleHit> ruleHits,
    List<AiFinding> findings,
    @JsonProperty("patch_fields") List<String> patchFields,
    @JsonProperty("confidence_ceiling") String confidenceCeiling,
    List<String> notes
) {

    public AiContext {
        objects = objects == null ? Map.of() : objects;
        facts = facts == null ? List.of() : List.copyOf(facts);
        ruleHits = ruleHits == null ? List.of() : List.copyOf(ruleHits);
        findings = findings == null ? List.of() : List.copyOf(findings);
        patchFields = patchFields == null ? List.of() : List.copyOf(patchFields);
        notes = notes == null ? List.of() : List.copyOf(notes);
    }

    public Optional<AiFact> fact(String key) {
        return facts.stream().filter(fact -> fact.key().equals(key)).findFirst();
    }
}
