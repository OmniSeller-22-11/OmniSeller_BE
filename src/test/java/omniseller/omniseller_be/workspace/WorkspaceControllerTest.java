package omniseller.omniseller_be.workspace;

import omniseller.omniseller_be.TestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class WorkspaceControllerTest extends TestBase {

    private AuthResult auth;

    @BeforeEach
    void setUp() throws Exception {
        auth = registerAndLogin("ws-owner@test.com", "Test1234!", "Owner", "WS Shop");
    }

    @Test
    void getMembers_asOwner_returns200() throws Exception {
        mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/members")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isArray());
    }

    @Test
    void getMembers_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/members"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void inviteMember_newEmail_returns200() throws Exception {
        mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/members/invite")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"staff@test.com","role":"STAFF"}
                    """))
            .andExpect(status().isOk());
    }
}
