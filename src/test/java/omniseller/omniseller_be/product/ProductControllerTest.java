package omniseller.omniseller_be.product;

import omniseller.omniseller_be.TestBase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProductControllerTest extends TestBase {

    private AuthResult auth;

    @BeforeEach
    void setUp() throws Exception {
        auth = registerAndLogin("product@test.com", "Test1234!", "Product User", "Product Shop");
    }

    @Test
    void getProducts_returns200_paginated() throws Exception {
        mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/products")
                .header("Authorization", "Bearer " + auth.accessToken())
                .param("page", "0")
                .param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").exists());
    }

    @Test
    void getProducts_withSearch_returns200() throws Exception {
        mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/products")
                .header("Authorization", "Bearer " + auth.accessToken())
                .param("search", "máy xay"))
            .andExpect(status().isOk());
    }

    @Test
    void createProduct_valid_returns200() throws Exception {
        mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/products")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Test Product","sku":"TEST-SKU-001","price":100000,"stock":50,"description":"Test desc"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.name").value("Test Product"));
    }

    @Test
    void createProduct_missingName_returns400() throws Exception {
        mockMvc.perform(post("/api/workspaces/" + auth.workspaceId() + "/products")
                .header("Authorization", "Bearer " + auth.accessToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"sku":"NO-NAME","price":100000,"stock":50}
                    """))
            .andExpect(status().isBadRequest());
    }
}
