package omniseller.omniseller_be.ai.service.implement;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.dto.AiExchange;
import omniseller.omniseller_be.ai.service.AiExchangeRecorder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AiExchangeRecorderImpl implements AiExchangeRecorder {

    private static final Logger log = LoggerFactory.getLogger(AiExchangeRecorderImpl.class);
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS")
        .withZone(ZoneOffset.UTC);
    private static final Pattern UNSAFE_FILE_CHARS = Pattern.compile("[^A-Za-z0-9._-]");
    private static final int SUFFIX_LENGTH = 8;

    private final AiProperties.Recording recording;
    private final ObjectMapper objectMapper;

    public AiExchangeRecorderImpl(AiProperties properties, ObjectMapper objectMapper) {
        this.recording = properties.recording();
        this.objectMapper = objectMapper;
    }

    @Override
    public void record(AiExchange exchange) {
        if (recording == null || !recording.enabled()) {
            return;
        }
        Instant recordedAt = Instant.now();
        Map<String, Object> document = new LinkedHashMap<>();
        document.put("provider", exchange.provider());
        document.put("model", exchange.model());
        document.put("schema", exchange.schemaName());
        document.put("recordedAt", recordedAt.toString());
        document.put("latencyMs", exchange.latencyMs());
        document.put("status", exchange.status());
        document.put("input", exchange.input());
        document.put("request", readJsonOrText(exchange.requestJson()));
        document.put("response", readJsonOrText(exchange.responseBody()));
        try {
            Path directory = Path.of(recording.directory());
            Files.createDirectories(directory);
            objectMapper.writerWithDefaultPrettyPrinter()
                .writeValue(directory.resolve(fileName(exchange, recordedAt)).toFile(), document);
        } catch (IOException e) {
            log.warn("Could not record AI exchange: {}", e.getMessage());
        }
    }

    private String fileName(AiExchange exchange, Instant recordedAt) {
        String label = exchange.provider() + "-" + exchange.model() + "-" + exchange.schemaName();
        String suffix = UUID.randomUUID().toString().substring(0, SUFFIX_LENGTH);
        return FILE_TIME.format(recordedAt) + "-" + UNSAFE_FILE_CHARS.matcher(label).replaceAll("-") + "-" + suffix + ".json";
    }

    private Object readJsonOrText(String value) {
        if (value == null || value.isBlank()) {
            return value;
        }
        try {
            return objectMapper.readTree(value);
        } catch (JsonProcessingException e) {
            return value;
        }
    }
}
