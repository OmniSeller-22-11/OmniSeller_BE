package omniseller.omniseller_be.common;

import omniseller.omniseller_be.TestBase;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class SecurityTest extends TestBase {

    @Test
    void protectedEndpoint_noToken_returns401() throws Exception {
        mockMvc.perform(get("/api/workspaces/00000000-0000-0000-0000-000000000001/members"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_invalidToken_returns401() throws Exception {
        mockMvc.perform(get("/api/workspaces/00000000-0000-0000-0000-000000000001/members")
                .header("Authorization", "Bearer invalid.token.here"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void publicEndpoint_plans_returns200() throws Exception {
        mockMvc.perform(get("/api/plans"))
            .andExpect(status().isOk());
    }

    @Test
    void publicEndpoint_register_accessible() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType("application/json")
                .content("""
                    {"email":"sec-test@test.com","password":"Test1234!","name":"Sec","workspaceName":"Shop"}
                    """))
            .andExpect(status().isCreated());
    }
}
