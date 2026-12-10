package omniseller.omniseller_be.ai.service.implement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.config.AiGuardrails;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import omniseller.omniseller_be.ai.dto.gateway.AiPrompt;
import omniseller.omniseller_be.ai.enums.AiTemplate;
import omniseller.omniseller_be.ai.service.AiPromptBuilder;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class AiPromptBuilderImpl implements AiPromptBuilder {

    private static final String SYSTEM_LOCATION = "ai/prompts/system.txt";
    private static final String TEMPLATES_LOCATION = "ai/prompts/templates.json";
    private static final String BANNED_PLACEHOLDER = "{{BANNED_PHRASES}}";

    private final ObjectMapper objectMapper;
    private final PromptTemplates templates;
    private final String systemPrompt;

    public AiPromptBuilderImpl(ObjectMapper objectMapper, AiGuardrails guardrails) {
        this.objectMapper = objectMapper;
        this.templates = loadTemplates(objectMapper);
        this.systemPrompt = loadText(SYSTEM_LOCATION).strip().replace(BANNED_PLACEHOLDER, guardrails.phrases().stream()
            .map(phrase -> "\"" + phrase + "\"")
            .collect(Collectors.joining(", ")));
    }

    @Override
    public AiPrompt build(AiContext context, List<String> previousViolations) {
        TemplateSpec spec = templates.templates().get(context.template());
        if (spec == null) {
            throw new IllegalArgumentException("Unknown AI template " + context.template());
        }
        StringBuilder user = new StringBuilder()
            .append("<nhiem_vu>").append(spec.instruction()).append("</nhiem_vu>\n")
            .append("<du_lieu>\n").append(dataJson(context)).append("\n</du_lieu>\n")
            .append("<doan_boi_den>").append(escape(context.selectedText())).append("</doan_boi_den>\n")
            .append("<cau_hoi>").append(escape(context.question())).append("</cau_hoi>");
        if (previousViolations != null && !previousViolations.isEmpty()) {
            user.append("\n<loi_lan_truoc>Câu trả lời trước bị từ chối vì: ")
                .append(escape(String.join("; ", previousViolations)))
                .append(". Trả lời lại và sửa đúng các lỗi này.</loi_lan_truoc>");
        }
        return new AiPrompt(context.template(), templates.version(), systemPrompt, user.toString(),
            spec.maxOutputTokens());
    }

    @Override
    public String promptVersion() {
        return templates.version();
    }

    @Override
    public List<String> requiredMetrics(String template) {
        TemplateSpec spec = templates.templates().get(template);
        return spec == null || spec.requiredMetrics() == null ? List.of() : spec.requiredMetrics();
    }

    private String dataJson(AiContext context) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("screen", context.screen());
        data.put("context_label", context.contextLabel());
        data.put("objects", context.objects());
        data.put("facts", context.facts());
        data.put("rule_hits", context.ruleHits());
        data.put("findings", context.findings());
        data.put("patch_fields", context.patchFields());
        data.put("confidence_ceiling", context.confidenceCeiling());
        data.put("notes", context.notes());
        try {
            return objectMapper.writeValueAsString(data);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize AI context", e);
        }
    }

    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("<", "&lt;").replace(">", "&gt;");
    }

    private static PromptTemplates loadTemplates(ObjectMapper objectMapper) {
        try (InputStream input = new ClassPathResource(TEMPLATES_LOCATION).getInputStream()) {
            PromptTemplates loaded = objectMapper.readValue(input, PromptTemplates.class);
            for (AiTemplate template : AiTemplate.values()) {
                if (!loaded.templates().containsKey(template.toJson())) {
                    throw new IllegalStateException("Prompt template missing for " + template.toJson());
                }
            }
            return loaded;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load AI prompt templates " + TEMPLATES_LOCATION, e);
        }
    }

    private static String loadText(String location) {
        try (InputStream input = new ClassPathResource(location).getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load " + location, e);
        }
    }

    record PromptTemplates(String version, Map<String, TemplateSpec> templates) {
    }

    record TemplateSpec(String instruction, Integer maxOutputTokens, List<String> requiredMetrics) {
    }
}
