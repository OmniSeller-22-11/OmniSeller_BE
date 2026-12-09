package omniseller.omniseller_be.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import omniseller.omniseller_be.ai.config.AiProperties;
import omniseller.omniseller_be.ai.dto.ChatGptAnalysisResult;
import omniseller.omniseller_be.ai.exception.AiProviderException;
import omniseller.omniseller_be.ai.service.implement.AiCompletionParserImpl;
import omniseller.omniseller_be.ai.service.implement.AiExchangeRecorderImpl;
import omniseller.omniseller_be.ai.service.implement.AiProviderServiceImpl;
import omniseller.omniseller_be.ai.service.implement.AiResponseValidatorImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiProviderParityTest {

    private static final String VALID_CONTENT = """
        {"verdict":"needs_improvement","riskLevel":"medium","reason":"Tiêu đề dài và lặp ý.","suggestion":"Bình giữ nhiệt inox 304 900ml giữ nóng 12 giờ"}""";
    private static final String TITLE = "Bình giữ nhiệt inox 304 giữ nóng 12 giờ dung tích 900ml";
    private static final String QUESTION = "Tiêu đề này ổn chưa?";

    private final ObjectMapper objectMapper = new ObjectMapper();
    private HttpServer server;
    private Path recordingDirectory;
    private volatile int replyStatus = 200;
    private volatile String replyBody = "{}";
    private volatile String lastRequestBody;
    private volatile String lastAuthorization;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            lastRequestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            lastAuthorization = exchange.getRequestHeaders().getFirst("Authorization");
            byte[] bytes = replyBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(replyStatus, bytes.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        });
        server.start();
        recordingDirectory = Files.createTempDirectory("ai-recordings");
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void openaiRequestUsesStrictSchemaAndOpenaiParameters() throws Exception {
        replyBody = completion(VALID_CONTENT, "stop");

        ChatGptAnalysisResult result = service("openai", "test-key", false).analyzeContent(TITLE, QUESTION, null, null);

        assertEquals("needs_improvement", result.verdict());
        JsonNode request = objectMapper.readTree(lastRequestBody);
        assertEquals("gpt-6-luna", request.path("model").asText());
        assertEquals("json_schema", request.path("response_format").path("type").asText());
        assertTrue(request.path("response_format").path("json_schema").path("strict").asBoolean());
        assertEquals(4000, request.path("max_completion_tokens").asInt());
        assertEquals("low", request.path("reasoning_effort").asText());
        assertFalse(request.has("max_tokens"));
        assertFalse(request.has("temperature"));
        assertEquals("Bearer test-key", lastAuthorization);

        JsonNode schema = request.path("response_format").path("json_schema").path("schema");
        assertFalse(schema.path("additionalProperties").asBoolean(true));
        assertEquals(4, schema.path("required").size());
    }

    @Test
    void ollamaRequestSendsTheSameContractWithOllamaParameters() throws Exception {
        replyBody = completion(VALID_CONTENT, "stop");
        service("openai", "test-key", false).analyzeContent(TITLE, QUESTION, null, null);
        JsonNode openaiRequest = objectMapper.readTree(lastRequestBody);

        service("ollama", null, false).analyzeContent(TITLE, QUESTION, null, null);
        JsonNode ollamaRequest = objectMapper.readTree(lastRequestBody);

        assertEquals(openaiRequest.path("messages"), ollamaRequest.path("messages"));
        assertEquals(openaiRequest.path("response_format"), ollamaRequest.path("response_format"));
        assertEquals("qwen3:1.7b", ollamaRequest.path("model").asText());
        assertEquals(1200, ollamaRequest.path("max_tokens").asInt());
        assertEquals(0.0, ollamaRequest.path("temperature").asDouble(-1));
        assertEquals("none", ollamaRequest.path("reasoning_effort").asText());
        assertFalse(ollamaRequest.has("max_completion_tokens"));
        assertNull(lastAuthorization);
    }

    @Test
    void truncatedOutputIsRejected() {
        replyBody = completion("{\"verdict\":\"risky\",\"riskLevel\":\"high\",\"reason\":\"Cụm", "length");

        assertFailure(AiProviderException.Reason.TRUNCATED, service("openai", "test-key", false));
    }

    @Test
    void refusalIsRejected() throws Exception {
        replyBody = objectMapper.writeValueAsString(Map.of(
            "choices", List.of(Map.of(
                "index", 0,
                "finish_reason", "stop",
                "message", Map.of("role", "assistant", "refusal", "Không thể hỗ trợ yêu cầu này.")))));

        assertFailure(AiProviderException.Reason.REFUSED, service("openai", "test-key", false));
    }

    @Test
    void fieldOutsideSchemaIsRejected() {
        replyBody = completion("""
            {"verdict":"ok","riskLevel":"low","reason":"Ổn.","suggestion":null,"score":3}""", "stop");

        assertFailure(AiProviderException.Reason.CONTRACT_MISMATCH, service("ollama", null, false));
    }

    @Test
    void verdictOutsideContractIsRejected() {
        replyBody = completion("""
            {"verdict":"great","riskLevel":"low","reason":"Ổn.","suggestion":null}""", "stop");

        assertFailure(AiProviderException.Reason.CONTRACT_VIOLATION, service("ollama", null, false));
    }

    @Test
    void suggestionContainingBannedPhraseIsRejected() {
        replyBody = completion("""
            {"verdict":"needs_improvement","riskLevel":"medium","reason":"Nên nhấn mạnh giá.","suggestion":"Bình giữ nhiệt giá rẻ nhất"}""", "stop");

        assertFailure(AiProviderException.Reason.CONTRACT_VIOLATION, service("openai", "test-key", false));
    }

    @Test
    void okVerdictOnBannedPhraseIsOverriddenByRules() {
        replyBody = completion("""
            {"verdict":"ok","riskLevel":"low","reason":"Ổn.","suggestion":null}""", "stop");

        ChatGptAnalysisResult result = service("openai", "test-key", false)
            .analyzeContent("Kem dưỡng Chữa Bệnh da", QUESTION, null, null);

        assertEquals("risky", result.verdict());
        assertEquals("high", result.riskLevel());
        assertEquals("Kem dưỡng [cần sửa] da", result.suggestion());
    }

    @Test
    void httpErrorIsRejected() {
        replyStatus = 400;
        replyBody = "{\"error\":{\"message\":\"Unsupported parameter\",\"type\":\"invalid_request_error\"}}";

        assertFailure(AiProviderException.Reason.HTTP_ERROR, service("openai", "test-key", false));
    }

    @Test
    void unreachableProviderIsRejected() throws IOException {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }
        AiProviderServiceImpl service = service("ollama", null, false, "http://127.0.0.1:" + closedPort);

        assertFailure(AiProviderException.Reason.TRANSPORT, service);
    }

    @Test
    void missingOpenaiKeyUsesRuleBasedFallbackWithoutCallingTheProvider() {
        ChatGptAnalysisResult result = service("openai", "", false)
            .analyzeContent("Giữ nhiệt triệt để 24h", QUESTION, null, null);

        assertEquals("risky", result.verdict());
        assertNull(lastRequestBody);
    }

    @Test
    void recordedExchangeReplaysAsFixture() throws Exception {
        replyBody = completion(VALID_CONTENT, "stop");
        service("ollama", null, true).analyzeContent(TITLE, QUESTION, "Shopee", null);

        List<Path> recorded;
        try (Stream<Path> files = Files.list(recordingDirectory)) {
            recorded = files.toList();
        }
        assertEquals(1, recorded.size());
        assertFalse(recorded.getFirst().getFileName().toString().contains(":"));
        JsonNode fixture = objectMapper.readTree(recorded.getFirst().toFile());
        assertEquals("ollama", fixture.path("provider").asText());
        assertEquals("Shopee", fixture.path("input").path("channelName").asText());
        assertTrue(fixture.path("request").has("response_format"));

        replay(recorded.getFirst().toString(), fixture);
    }

    @Test
    void fixturesReplayWithTheirExpectedOutcome() throws Exception {
        URL root = getClass().getResource("/ai-fixtures");
        assertNotNull(root);
        List<Path> fixtures;
        try (Stream<Path> files = Files.walk(Path.of(root.toURI()))) {
            fixtures = files.filter(path -> path.toString().endsWith(".json")).sorted().toList();
        }
        assertFalse(fixtures.isEmpty());
        for (Path file : fixtures) {
            replay(file.getFileName().toString(), objectMapper.readTree(file.toFile()));
        }
    }

    private void replay(String name, JsonNode fixture) throws Exception {
        replyStatus = fixture.path("status").asInt(200);
        JsonNode response = fixture.path("response");
        replyBody = response.isTextual() ? response.asText() : response.toString();
        lastRequestBody = null;

        JsonNode input = fixture.path("input");
        AiProviderServiceImpl service = service(fixture.path("provider").asText(), "test-key", false);
        String expected = fixture.path("expect").asText("OK");
        if ("OK".equals(expected)) {
            assertDoesNotThrow(() -> call(service, input), name);
        } else {
            AiProviderException failure = assertThrows(AiProviderException.class, () -> call(service, input), name);
            assertEquals(expected, failure.getReason().name(), name);
        }

        if (fixture.has("request")) {
            JsonNode currentRequest = objectMapper.readTree(lastRequestBody);
            assertEquals(fixture.path("request").path("messages"), currentRequest.path("messages"),
                name + ": prompt changed since this fixture was recorded, record it again");
            assertEquals(fixture.path("request").path("response_format"), currentRequest.path("response_format"),
                name + ": schema changed since this fixture was recorded, record it again");
        }
    }

    private static ChatGptAnalysisResult call(AiProviderServiceImpl service, JsonNode input) {
        return service.analyzeContent(
            input.path("selectedText").asText(),
            input.path("userQuestion").asText(),
            textOrNull(input, "channelName"),
            textOrNull(input, "productName"));
    }

    private static String textOrNull(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isTextual() ? value.asText() : null;
    }

    private void assertFailure(AiProviderException.Reason expected, AiProviderServiceImpl service) {
        AiProviderException failure = assertThrows(AiProviderException.class,
            () -> service.analyzeContent(TITLE, QUESTION, null, null));
        assertEquals(expected, failure.getReason());
    }

    private String completion(String content, String finishReason) {
        try {
            return objectMapper.writeValueAsString(Map.of(
                "object", "chat.completion",
                "choices", List.of(Map.of(
                    "index", 0,
                    "finish_reason", finishReason,
                    "message", Map.of("role", "assistant", "content", content))),
                "usage", Map.of("prompt_tokens", 10, "completion_tokens", 20)));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private AiProviderServiceImpl service(String provider, String openaiKey, boolean recording) {
        return service(provider, openaiKey, recording, "http://127.0.0.1:" + server.getAddress().getPort());
    }

    private AiProviderServiceImpl service(String provider, String openaiKey, boolean recording, String baseUrl) {
        AiProperties properties = new AiProperties(
            provider,
            new AiProperties.ProviderSettings(baseUrl, null, "qwen3:1.7b", "none", 0.0, "max_tokens", 1200, 5),
            new AiProperties.ProviderSettings(baseUrl, openaiKey, "gpt-6-luna", "low", null, "max_completion_tokens", 4000, 5),
            new AiProperties.Recording(recording, recordingDirectory.toString()));
        return new AiProviderServiceImpl(
            properties,
            objectMapper,
            new AiCompletionParserImpl(objectMapper),
            new AiResponseValidatorImpl(),
            new AiExchangeRecorderImpl(properties, objectMapper));
    }
}
