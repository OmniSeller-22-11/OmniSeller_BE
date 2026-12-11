package omniseller.omniseller_be.ai.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public class AiSseWriter {

    private static final String CONTENT_TYPE = "text/event-stream";

    private final HttpServletResponse response;
    private final ObjectMapper objectMapper;
    private PrintWriter writer;
    private boolean closed;

    public AiSseWriter(HttpServletResponse response, ObjectMapper objectMapper) {
        this.response = response;
        this.objectMapper = objectMapper;
    }

    public void open() throws IOException {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(CONTENT_TYPE);
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        writer = response.getWriter();
        response.flushBuffer();
    }

    public void headline(String delta) {
        event("headline", Map.of("delta", delta));
    }

    public synchronized void event(String name, Object payload) {
        if (closed || writer == null) {
            return;
        }
        try {
            writer.write("event: " + name + "\n");
            writer.write("data: " + objectMapper.writeValueAsString(payload) + "\n\n");
            writer.flush();
            response.flushBuffer();
            closed = writer.checkError();
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialize stream event", e);
        } catch (IOException e) {
            closed = true;
        }
    }
}
