package com.upc.ld_admintool.domain.services.auth;

import com.upc.ld_admintool.domain.services.auth.AdminAuthService.LoginResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@DisplayName("AdminAuthService - login with Learning Dashboard users")
class AdminAuthServiceTest {

    private static final String LOGIN_URL = "http://tomcat:8080/login";

    private JdbcTemplate jdbcTemplate;
    private MockRestServiceServer ldServer;
    private AdminAuthService service;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        RestTemplate restTemplate = new RestTemplate();
        ldServer = MockRestServiceServer.bindTo(restTemplate).build();
        service = new AdminAuthService(jdbcTemplate, LOGIN_URL, restTemplate);
    }

    private void ldAcceptsLogin() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.AUTHORIZATION, "Bearer some.jwt.token");
        ldServer.expect(requestTo(LOGIN_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("{\"username\":\"alice\",\"password\":\"secret\"}"))
                .andRespond(withSuccess().headers(headers));
    }

    private void userIsAdmin(Boolean admin) {
        when(jdbcTemplate.queryForList(AdminAuthService.ADMIN_QUERY, Boolean.class, "alice"))
                .thenReturn(admin == null ? List.of() : List.of(admin));
    }

    @Test
    @DisplayName("An LD admin with valid credentials can log in")
    void adminWithValidCredentials() {
        ldAcceptsLogin();
        userIsAdmin(true);

        assertEquals(LoginResult.SUCCESS, service.login("alice", "secret"));
        ldServer.verify();
    }

    @Test
    @DisplayName("A valid LD user that is not admin is rejected")
    void nonAdminWithValidCredentials() {
        ldAcceptsLogin();
        userIsAdmin(false);

        assertEquals(LoginResult.NOT_ADMIN, service.login("alice", "secret"));
    }

    @Test
    @DisplayName("A user missing from the users table is not admin")
    void userMissingFromTable() {
        ldAcceptsLogin();
        userIsAdmin(null);

        assertEquals(LoginResult.NOT_ADMIN, service.login("alice", "secret"));
    }

    @Test
    @DisplayName("Credentials rejected by LD with 401 are invalid and the table is not read")
    void credentialsRejectedByLd() {
        ldServer.expect(requestTo(LOGIN_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertEquals(LoginResult.INVALID_CREDENTIALS, service.login("alice", "wrong"));
        verify(jdbcTemplate, never()).queryForList(anyString(), eq(Boolean.class), anyString());
    }

    @Test
    @DisplayName("LD's 302 redirect to /login?error=... on bad credentials is invalid")
    void credentialsRejectedByLdWithRedirect() {
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.LOCATION, "/login?error=401+Authentication+Failed:+Bad+credentials");
        ldServer.expect(requestTo(LOGIN_URL)).andRespond(withStatus(HttpStatus.FOUND).headers(headers));

        assertEquals(LoginResult.INVALID_CREDENTIALS, service.login("alice", "wrong"));
        verify(jdbcTemplate, never()).queryForList(anyString(), eq(Boolean.class), anyString());
    }

    @Test
    @DisplayName("An LD answer without a Bearer token is not a valid login")
    void ldAnswerWithoutToken() {
        ldServer.expect(requestTo(LOGIN_URL)).andRespond(withSuccess());

        assertEquals(LoginResult.INVALID_CREDENTIALS, service.login("alice", "secret"));
    }

    @Test
    @DisplayName("Blank credentials are invalid without calling LD")
    void blankCredentials() {
        assertEquals(LoginResult.INVALID_CREDENTIALS, service.login(" ", "secret"));
        assertEquals(LoginResult.INVALID_CREDENTIALS, service.login("alice", ""));
        assertEquals(LoginResult.INVALID_CREDENTIALS, service.login(null, null));
        ldServer.verify();
    }

    @Test
    @DisplayName("An LD server error makes the login unavailable")
    void ldServerError() {
        ldServer.expect(requestTo(LOGIN_URL)).andRespond(withServerError());

        assertThrows(AuthServiceUnavailableException.class, () -> service.login("alice", "secret"));
    }

    @Test
    @DisplayName("An unexpected LD client error makes the login unavailable")
    void ldNotFound() {
        ldServer.expect(requestTo(LOGIN_URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThrows(AuthServiceUnavailableException.class, () -> service.login("alice", "secret"));
    }

    @Test
    @DisplayName("A database error makes the login unavailable")
    void databaseError() {
        ldAcceptsLogin();
        when(jdbcTemplate.queryForList(AdminAuthService.ADMIN_QUERY, Boolean.class, "alice"))
                .thenThrow(new DataAccessResourceFailureException("down"));

        assertThrows(AuthServiceUnavailableException.class, () -> service.login("alice", "secret"));
    }

    @Test
    @DisplayName("The LD login URL is derived from the LD API URL")
    void loginUrlFromApiUrl() {
        assertEquals("http://tomcat:8080/login", AdminAuthService.ldLoginUrl("http://tomcat:8080/api"));
        assertEquals("http://tomcat:8080/login", AdminAuthService.ldLoginUrl("http://tomcat:8080/api/"));
        assertEquals("https://ld.example.org/login", AdminAuthService.ldLoginUrl(" https://ld.example.org/api "));
        assertEquals("http://localhost:8888/login", AdminAuthService.ldLoginUrl("http://localhost:8888"));
    }
}
