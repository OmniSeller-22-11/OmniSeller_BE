package omniseller.omniseller_be.common.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import omniseller.omniseller_be.common.mail.MailMessage;
import omniseller.omniseller_be.common.mail.MailProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Service
public class MailServiceImpl implements MailService {

    private static final Logger log = LoggerFactory.getLogger(MailServiceImpl.class);

    private final MailProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public MailServiceImpl(MailProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        Duration timeout = Duration.ofSeconds(Math.max(1, properties.timeoutSeconds()));
        HttpClient httpClient = HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(timeout)
            .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(timeout);
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    @Override
    public boolean configured() {
        return properties.configured();
    }

    @Override
    public boolean send(MailMessage message) {
        if (!configured()) {
            log.info("Mail provider not configured, skipped email \"{}\"", message.subject());
            return false;
        }
        try {
            if (MailProperties.BREVO.equals(properties.provider())) {
                restClient.post()
                    .uri(properties.brevoUrl())
                    .header("api-key", properties.apiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(write(brevo(message)))
                    .retrieve()
                    .toBodilessEntity();
            } else {
                restClient.post()
                    .uri(properties.resendUrl())
                    .header("Authorization", "Bearer " + properties.apiKey())
                    .header("Idempotency-Key", message.idempotencyKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(write(resend(message)))
                    .retrieve()
                    .toBodilessEntity();
            }
            return true;
        } catch (RestClientException e) {
            log.warn("Sending email via {} failed: {}", properties.provider(), e.getMessage());
            return false;
        }
    }

    private ObjectNode resend(MailMessage message) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("from", sender());
        body.putArray("to").add(message.to());
        body.put("subject", message.subject());
        body.put("html", message.html());
        body.put("text", message.text());
        return body;
    }

    private ObjectNode brevo(MailMessage message) {
        ObjectNode body = objectMapper.createObjectNode();
        ObjectNode sender = body.putObject("sender");
        sender.put("email", properties.fromEmail());
        sender.put("name", properties.fromName());
        body.putArray("to").addObject().put("email", message.to());
        body.put("subject", message.subject());
        body.put("htmlContent", message.html());
        return body;
    }

    private String sender() {
        return properties.fromName() == null || properties.fromName().isBlank()
            ? properties.fromEmail()
            : properties.fromName() + " <" + properties.fromEmail() + ">";
    }

    private byte[] write(ObjectNode body) {
        try {
            return objectMapper.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot serialise email", e);
        }
    }
}
