package com.upc.ld_admintool.rest.controllers;

import com.upc.ld_admintool.domain.services.auth.AdminAuthService;
import com.upc.ld_admintool.domain.services.auth.AdminAuthService.LoginResult;
import com.upc.ld_admintool.domain.services.auth.AuthServiceUnavailableException;
import com.upc.ld_admintool.rest.auth.AdminSessionInterceptor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AuthController.class)
@DisplayName("AuthController - Admin Tool login")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminAuthService adminAuthService;

    private static String body(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    @DisplayName("POST /api/auth/login opens a session for an LD admin")
    void loginSuccess() throws Exception {
        when(adminAuthService.login("alice", "secret")).thenReturn(LoginResult.SUCCESS);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(" alice ", "secret")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);
        assertEquals("alice", session.getAttribute(AdminSessionInterceptor.SESSION_USER_ATTRIBUTE));
    }

    @Test
    @DisplayName("Logging in replaces the previous session")
    void loginReplacesSession() throws Exception {
        when(adminAuthService.login("alice", "secret")).thenReturn(LoginResult.SUCCESS);
        MockHttpSession oldSession = new MockHttpSession();

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .session(oldSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("alice", "secret")))
                .andExpect(status().isOk())
                .andReturn();

        assertTrue(oldSession.isInvalid());
        assertEquals("alice", result.getRequest().getSession(false)
                .getAttribute(AdminSessionInterceptor.SESSION_USER_ATTRIBUTE));
    }

    @Test
    @DisplayName("POST /api/auth/login answers 401 for invalid credentials")
    void loginInvalidCredentials() throws Exception {
        when(adminAuthService.login("alice", "wrong")).thenReturn(LoginResult.INVALID_CREDENTIALS);

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("alice", "wrong")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid username or password"))
                .andReturn();

        assertEquals(null, result.getRequest().getSession(false));
    }

    @Test
    @DisplayName("POST /api/auth/login answers 403 for a user that is not admin")
    void loginNotAdmin() throws Exception {
        when(adminAuthService.login("bob", "secret")).thenReturn(LoginResult.NOT_ADMIN);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("bob", "secret")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @DisplayName("POST /api/auth/login answers 503 when LD cannot be reached")
    void loginUnavailable() throws Exception {
        when(adminAuthService.login("alice", "secret"))
                .thenThrow(new AuthServiceUnavailableException("down", null));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("alice", "secret")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @DisplayName("GET /api/auth/me returns the logged-in admin")
    void currentUser() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AdminSessionInterceptor.SESSION_USER_ATTRIBUTE, "alice");

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("alice"));
    }

    @Test
    @DisplayName("GET /api/auth/me answers 401 without a session")
    void currentUserWithoutSession() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("POST /api/auth/logout closes the session")
    void logout() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AdminSessionInterceptor.SESSION_USER_ATTRIBUTE, "alice");

        mockMvc.perform(post("/api/auth/logout").session(session))
                .andExpect(status().isNoContent());

        assertTrue(session.isInvalid());
    }
}
