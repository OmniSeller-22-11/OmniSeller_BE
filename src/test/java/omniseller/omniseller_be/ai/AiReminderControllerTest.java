package omniseller.omniseller_be.ai;

import omniseller.omniseller_be.TestBase;
import omniseller.omniseller_be.ai.service.AiProviderService;
import omniseller.omniseller_be.ai.dto.ChatGptAnalysisResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import omniseller.omniseller_be.ai.service.AiReminderService;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AiReminderControllerTest extends TestBase {

    @MockitoBean
    private AiProviderService aiProviderService;

    @Autowired
    private AiReminderService aiReminderService;

    private AuthResult auth;

    @BeforeEach
    void setUp() throws Exception {
        auth = registerAndLogin("reminder-test@test.com", "Test1234!", "Reminder User", "Reminder Shop");
    }

    @Test
    void getReminders_returns200() throws Exception {
        mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/ai/reminders")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isArray());
    }
}
