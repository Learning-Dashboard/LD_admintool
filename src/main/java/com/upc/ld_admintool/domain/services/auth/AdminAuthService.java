package com.upc.ld_admintool.domain.services.auth;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * Checks Admin Tool logins against the Learning Dashboard users: the LD login
 * endpoint verifies the username and password, and only users with
 * {@code admin = true} in the LD users table may enter.
 */
@Service
public class AdminAuthService {

    public enum LoginResult {
        SUCCESS,
        INVALID_CREDENTIALS,
        NOT_ADMIN
    }

    /** Table of the LD {@code AppUser} entity. */
    static final String ADMIN_QUERY = "SELECT admin FROM appuser WHERE username = ?";

    private final JdbcTemplate jdbcTemplate;
    private final RestTemplate restTemplate;
    private final String ldLoginUrl;

    @Autowired
    public AdminAuthService(JdbcTemplate jdbcTemplate, @Value("${ld.api.url}") String ldApiUrl) {
        this(jdbcTemplate, ldLoginUrl(ldApiUrl), defaultRestTemplate());
    }

    AdminAuthService(JdbcTemplate jdbcTemplate, String ldLoginUrl, RestTemplate restTemplate) {
        this.jdbcTemplate = jdbcTemplate;
        this.ldLoginUrl = ldLoginUrl;
        this.restTemplate = restTemplate;
    }

    private static RestTemplate defaultRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(10_000);
        return new RestTemplate(factory);
    }

    /** The LD login endpoint is next to its API: {@code http://host/api} -> {@code http://host/login}. */
    static String ldLoginUrl(String ldApiUrl) {
        String base = ldApiUrl == null ? "" : ldApiUrl.trim().replaceAll("/+$", "");
        if (base.endsWith("/api")) {
            base = base.substring(0, base.length() - "/api".length());
        }
        return base + "/login";
    }

    /**
     * @throws AuthServiceUnavailableException if the LD login endpoint or the
     *                                         users table cannot be reached
     */
    public LoginResult login(String username, String password) {
        if (isBlank(username) || isBlank(password)) {
            return LoginResult.INVALID_CREDENTIALS;
        }
        if (!ldAcceptsCredentials(username, password)) {
            return LoginResult.INVALID_CREDENTIALS;
        }
        return isAdmin(username) ? LoginResult.SUCCESS : LoginResult.NOT_ADMIN;
    }

    /**
     * A JSON login makes LD answer with its JWT in the Authorization header
     * (the browser login answers with a cookie and a redirect instead).
     */
    private boolean ldAcceptsCredentials(String username, String password) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> request =
                new HttpEntity<>(Map.of("username", username, "password", password), headers);

        try {
            ResponseEntity<Void> response = restTemplate.exchange(ldLoginUrl, HttpMethod.POST, request, Void.class);
            String authorization = response.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
            return response.getStatusCode().is2xxSuccessful()
                    && authorization != null
                    && authorization.startsWith("Bearer ");
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.UNAUTHORIZED)
                    || e.getStatusCode().isSameCodeAs(HttpStatus.FORBIDDEN)) {
                return false;
            }
            throw new AuthServiceUnavailableException("The Learning Dashboard login at " + ldLoginUrl
                    + " answered " + e.getStatusCode().value(), e);
        } catch (RestClientException e) {
            throw new AuthServiceUnavailableException("The Learning Dashboard login at " + ldLoginUrl
                    + " could not be reached: " + e.getMessage(), e);
        }
    }

    private boolean isAdmin(String username) {
        try {
            List<Boolean> admin = jdbcTemplate.queryForList(ADMIN_QUERY, Boolean.class, username);
            return !admin.isEmpty() && Boolean.TRUE.equals(admin.get(0));
        } catch (DataAccessException e) {
            throw new AuthServiceUnavailableException("The Learning Dashboard users table could not be read: "
                    + e.getMessage(), e);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
