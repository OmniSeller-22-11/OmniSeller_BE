package omniseller.omniseller_be.audit;

import omniseller.omniseller_be.TestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuditControllerTest extends TestBase {

    private AuthResult auth;

    @BeforeEach
    void setUp() throws Exception {
        auth = registerAndLogin("audit@test.com", "Test1234!", "Audit User", "Audit Shop");
    }

    @Test
    void getAuditLog_returns200() throws Exception {
        mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/audit-log")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").exists());
    }

    @Test
    void getAuditLog_withDateRange_returns200() throws Exception {
        mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/audit-log")
                .header("Authorization", "Bearer " + auth.accessToken())
                .param("from", "2026-10-01")
                .param("to", "2026-10-13"))
            .andExpect(status().isOk());
    }
}
