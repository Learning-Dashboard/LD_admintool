package com.upc.ld_admintool.rest.controllers;

import com.upc.ld_admintool.domain.services.auth.AdminAuthService;
import com.upc.ld_admintool.domain.services.auth.AdminAuthService.LoginResult;
import com.upc.ld_admintool.domain.services.auth.AuthServiceUnavailableException;
import com.upc.ld_admintool.rest.DTO.AdminUserDTO;
import com.upc.ld_admintool.rest.DTO.LoginRequestDTO;
import com.upc.ld_admintool.rest.auth.AdminSessionInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Admin Tool login with a Learning Dashboard account. Only LD admins get a
 * session; the session cookie authenticates the rest of the API.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final Logger log = LoggerFactory.getLogger(AuthController.class);

    private final AdminAuthService adminAuthService;

    public AuthController(AdminAuthService adminAuthService) {
        this.adminAuthService = adminAuthService;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequestDTO credentials, HttpServletRequest request) {
        String username = credentials.getUsername() == null ? null : credentials.getUsername().trim();

        LoginResult result;
        try {
            result = adminAuthService.login(username, credentials.getPassword());
        } catch (AuthServiceUnavailableException e) {
            log.error("Admin Tool login failed: {}", e.getMessage());
            return error(HttpStatus.SERVICE_UNAVAILABLE, "The Learning Dashboard is not available. Try again later.");
        }

        switch (result) {
            case SUCCESS:
                // A new session on every login, so an old session id cannot be reused.
                HttpSession oldSession = request.getSession(false);
                if (oldSession != null) {
                    oldSession.invalidate();
                }
                request.getSession(true).setAttribute(AdminSessionInterceptor.SESSION_USER_ATTRIBUTE, username);
                return ResponseEntity.ok(new AdminUserDTO(username));
            case NOT_ADMIN:
                return error(HttpStatus.FORBIDDEN, "Only Learning Dashboard administrators can access the Admin Tool");
            default:
                return error(HttpStatus.UNAUTHORIZED, "Invalid username or password");
        }
    }

    @GetMapping("/me")
    public ResponseEntity<?> currentUser(HttpServletRequest request) {
        String username = AdminSessionInterceptor.loggedInUser(request);
        if (username == null) {
            return error(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return ResponseEntity.ok(new AdminUserDTO(username));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return ResponseEntity.noContent().build();
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(Map.of("error", message));
    }
}
