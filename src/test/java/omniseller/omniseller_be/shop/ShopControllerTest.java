package omniseller.omniseller_be.shop;

import omniseller.omniseller_be.TestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ShopControllerTest extends TestBase {

    private AuthResult auth;

    @BeforeEach
    void setUp() throws Exception {
        auth = registerAndLogin("shop-test@test.com", "Test1234!", "Shop User", "Shop Test");
    }

    @Test
    void getShops_returns200() throws Exception {
        mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/shops")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isArray());
    }
}
