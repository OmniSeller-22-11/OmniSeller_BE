package omniseller.omniseller_be.auth;

import omniseller.omniseller_be.TestBase;
import omniseller.omniseller_be.auth.google.GoogleIdentity;
import omniseller.omniseller_be.auth.google.GoogleTokenVerifier;
import omniseller.omniseller_be.common.exception.ServiceUnavailableException;
import omniseller.omniseller_be.common.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GoogleAuthControllerTest extends TestBase {

    @MockitoBean
    private GoogleTokenVerifier googleTokenVerifier;

    private ResultActions postGoogle(String credential) throws Exception {
        return mockMvc.perform(post("/api/auth/google")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"credential\":\"" + credential + "\"}"));
    }

    @Test
    void newGoogleUser_createsAccountAndReturns201() throws Exception {
        when(googleTokenVerifier.verify("token-new"))
            .thenReturn(new GoogleIdentity("google-sub-new", "google-new@test.com", "Google New"));

        postGoogle("token-new")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.data.user.email").value("google-new@test.com"))
            .andExpect(jsonPath("$.data.workspace.name").value("Cửa hàng của Google New"))
            .andExpect(jsonPath("$.data.workspace.planCode").value("standard"))
            .andExpect(cookie().exists("omni_refresh"));
    }

    @Test
    void returningGoogleUser_returns200() throws Exception {
        when(googleTokenVerifier.verify("token-return"))
            .thenReturn(new GoogleIdentity("google-sub-return", "google-return@test.com", "Google Return"));

        postGoogle("token-return").andExpect(status().isCreated());
        postGoogle("token-return")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.user.email").value("google-return@test.com"))
            .andExpect(cookie().exists("omni_refresh"));
    }

    @Test
    void existingPasswordUser_isLinkedNotDuplicated() throws Exception {
        AuthResult registered = register("linked@test.com", "Test1234!", "Linked User", "Linked Shop");
        when(googleTokenVerifier.verify("token-link"))
            .thenReturn(new GoogleIdentity("google-sub-link", "linked@test.com", "Linked User"));

        postGoogle("token-link")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.user.id").value(registered.userId()))
            .andExpect(jsonPath("$.data.workspace.name").value("Linked Shop"));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"linked@test.com\",\"password\":\"Test1234!\"}"))
            .andExpect(status().isOk());
    }

    @Test
    void googleOnlyUser_cannotLoginWithPassword() throws Exception {
        when(googleTokenVerifier.verify("token-only"))
            .thenReturn(new GoogleIdentity("google-sub-only", "google-only@test.com", "Google Only"));
        postGoogle("token-only").andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"google-only@test.com\",\"password\":\"AnyPass123!\"}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidToken_returns401() throws Exception {
        when(googleTokenVerifier.verify(anyString()))
            .thenThrow(new UnauthorizedException(GoogleTokenVerifier.INVALID_TOKEN_MESSAGE));

        postGoogle("token-bad")
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value(GoogleTokenVerifier.INVALID_TOKEN_MESSAGE));
    }

    @Test
    void googleNotConfigured_returns503() throws Exception {
        when(googleTokenVerifier.verify(anyString()))
            .thenThrow(new ServiceUnavailableException(GoogleTokenVerifier.DISABLED_MESSAGE));

        postGoogle("token-any").andExpect(status().isServiceUnavailable());
    }

    @Test
    void blankCredential_returns400() throws Exception {
        postGoogle("").andExpect(status().isBadRequest());
    }
}
