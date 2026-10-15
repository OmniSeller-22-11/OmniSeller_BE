package omniseller.omniseller_be;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import jakarta.servlet.http.Cookie;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@AutoConfigureMockMvc
public abstract class TestBase {

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    protected record AuthResult(String accessToken, String workspaceId, String userId, Cookie refreshCookie) {}

    protected AuthResult registerAndLogin(String email, String password, String name, String workspaceName) throws Exception {
        String body = objectMapper.writeValueAsString(new java.util.LinkedHashMap<>() {{
            put("email", email);
            put("password", password);
            put("name", name);
            put("workspaceName", workspaceName);
        }});

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andReturn();

        if (result.getResponse().getStatus() == 201) {
            return extractAuth(result);
        }

        // Already registered, login instead
        result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new java.util.LinkedHashMap<>() {{
                    put("email", email);
                    put("password", password);
                }})))
            .andReturn();

        return extractAuth(result);
    }

    protected AuthResult register(String email, String password, String name, String workspaceName) throws Exception {
        String body = objectMapper.writeValueAsString(new java.util.LinkedHashMap<>() {{
            put("email", email);
            put("password", password);
            put("name", name);
            put("workspaceName", workspaceName);
        }});

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andReturn();

        return extractAuth(result);
    }

    protected AuthResult login(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(new java.util.LinkedHashMap<>() {{
            put("email", email);
            put("password", password);
        }});

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andReturn();

        return extractAuth(result);
    }

    private AuthResult extractAuth(MvcResult result) throws Exception {
        String json = result.getResponse().getContentAsString();
        JsonNode root = objectMapper.readTree(json);
        JsonNode data = root.path("data");
        String token = data.path("accessToken").asText(null);
        String wsId = data.path("workspace").path("id").asText(null);
        String userId = data.path("user").path("id").asText(null);
        Cookie cookie = result.getResponse().getCookie("omni_refresh");
        return new AuthResult(token, wsId, userId, cookie);
    }
}
