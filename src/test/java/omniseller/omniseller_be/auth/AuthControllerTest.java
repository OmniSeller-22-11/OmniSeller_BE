package omniseller.omniseller_be.auth;

import omniseller.omniseller_be.TestBase;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import jakarta.servlet.http.Cookie;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthControllerTest extends TestBase {

    @Test
    void register_newEmail_returns201() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"new@test.com","password":"Test1234!","name":"New User","workspaceName":"New Shop"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.data.user.email").value("new@test.com"))
            .andExpect(jsonPath("$.data.workspace.name").value("New Shop"))
            .andExpect(cookie().exists("omni_refresh"));
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"dup@test.com","password":"Test1234!","name":"Dup User","workspaceName":"Shop"}
                    """))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"dup@test.com","password":"Test1234!","name":"Dup User","workspaceName":"Shop"}
                    """))
            .andExpect(status().isConflict());
    }

    @Test
    void register_invalidEmail_returns400() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"not-an-email","password":"Test1234!","name":"User","workspaceName":"Shop"}
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void register_shortPassword_returns400() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"short@test.com","password":"Test1","name":"User","workspaceName":"Shop"}
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void register_blankName_returns400() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"blank@test.com","password":"Test1234!","name":"","workspaceName":"Shop"}
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void login_correctCredentials_returns200() throws Exception {
        register("login@test.com", "Test1234!", "Login User", "Shop");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"login@test.com","password":"Test1234!"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
            .andExpect(cookie().exists("omni_refresh"));
    }

    @Test
    void login_wrongPassword_returns401() throws Exception {
        register("wrong@test.com", "Test1234!", "User", "Shop");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"wrong@test.com","password":"WrongPass!"}
                    """))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void login_unknownEmail_returns401() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"unknown@test.com","password":"Test1234!"}
                    """))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void refresh_validCookie_returns200() throws Exception {
        AuthResult auth = register("refresh@test.com", "Test1234!", "User", "Shop");

        mockMvc.perform(post("/api/auth/refresh")
                .cookie(auth.refreshCookie()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
            .andExpect(cookie().exists("omni_refresh"));
    }

    @Test
    void refresh_noCookie_returns401() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void logout_authenticated_returns200() throws Exception {
        AuthResult auth = register("logout@test.com", "Test1234!", "User", "Shop");

        mockMvc.perform(delete("/api/auth/logout")
                .header("Authorization", "Bearer " + auth.accessToken())
                .cookie(auth.refreshCookie()))
            .andExpect(status().isOk())
            .andExpect(cookie().maxAge("omni_refresh", 0));
    }

    @Test
    void logout_unauthenticated_returns401() throws Exception {
        mockMvc.perform(delete("/api/auth/logout"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void register_endToEnd_createsWorkspaceAndMembership() throws Exception {
        AuthResult auth = register("e2e@test.com", "Test1234!", "E2E User", "E2E Shop");

        mockMvc.perform(get("/api/workspaces/" + auth.workspaceId() + "/members")
                .header("Authorization", "Bearer " + auth.accessToken()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data").isArray())
            .andExpect(jsonPath("$.data[0].role").value("owner"));
    }
}
