package omniseller.omniseller_be.ai.mapper;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.dto.answer.AiAnswer;
import omniseller.omniseller_be.ai.dto.context.AiContext;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class AiAnswerConverter {

    private static final TypeReference<LinkedHashMap<String, Object>> MAP_TYPE = new TypeReference<>() {
    };

    private final ObjectMapper objectMapper;

    public AiAnswerConverter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public AiAnswer toAnswer(Map<String, Object> value) {
        return value == null ? null : objectMapper.convertValue(value, AiAnswer.class);
    }

    public Map<String, Object> toMap(AiAnswer answer) {
        return answer == null ? null : objectMapper.convertValue(answer, MAP_TYPE);
    }

    public Map<String, Object> toMap(AiContext context) {
        return context == null ? null : objectMapper.convertValue(context, MAP_TYPE);
    }
}
