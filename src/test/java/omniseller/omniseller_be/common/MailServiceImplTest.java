package omniseller.omniseller_be.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import omniseller.omniseller_be.common.mail.MailMessage;
import omniseller.omniseller_be.common.mail.MailProperties;
import omniseller.omniseller_be.common.service.MailServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MailServiceImplTest {

    private static final MailMessage MESSAGE = new MailMessage("lan@example.com", "Lời mời", "<p>Hi</p>", "Hi", "invite-1");

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, String> seen = new ConcurrentHashMap<>();
    private HttpServer server;
    private int status = 200;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            seen.put("path", exchange.getRequestURI().getPath());
            seen.put("auth", String.valueOf(exchange.getRequestHeaders().getFirst("Authorization")));
            seen.put("apiKey", String.valueOf(exchange.getRequestHeaders().getFirst("api-key")));
            seen.put("idempotency", String.valueOf(exchange.getRequestHeaders().getFirst("Idempotency-Key")));
            seen.put("body", new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] reply = "{\"id\":\"1\"}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, reply.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(reply);
            }
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void resendGetsBearerKeyIdempotencyAndFromWithName() throws Exception {
        assertTrue(service("resend").send(MESSAGE));

        JsonNode body = objectMapper.readTree(seen.get("body"));
        assertEquals("/resend", seen.get("path"));
        assertEquals("Bearer key-1", seen.get("auth"));
        assertEquals("invite-1", seen.get("idempotency"));
        assertEquals("22.11 Creative <no-reply@2211.vn>", body.path("from").asText());
        assertEquals("lan@example.com", body.path("to").get(0).asText());
        assertEquals("<p>Hi</p>", body.path("html").asText());
    }

    @Test
    void brevoGetsApiKeyHeaderAndSenderObject() throws Exception {
        assertTrue(service("brevo").send(MESSAGE));

        JsonNode body = objectMapper.readTree(seen.get("body"));
        assertEquals("/brevo", seen.get("path"));
        assertEquals("key-1", seen.get("apiKey"));
        assertEquals("no-reply@2211.vn", body.path("sender").path("email").asText());
        assertEquals("lan@example.com", body.path("to").get(0).path("email").asText());
        assertEquals("<p>Hi</p>", body.path("htmlContent").asText());
    }

    @Test
    void providerErrorOrMissingConfigReportsNotSent() {
        status = 422;
        assertFalse(service("resend").send(MESSAGE));
        assertFalse(service("none").send(MESSAGE));
    }

    private MailServiceImpl service(String provider) {
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        return new MailServiceImpl(new MailProperties(provider, "key-1", "no-reply@2211.vn", "22.11 Creative",
            base + "/resend", base + "/brevo", 5), objectMapper);
    }
}
