package com.upc.ld_admintool.rest.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/** Rejects API calls that do not come from a logged-in LD admin. */
public class AdminSessionInterceptor implements HandlerInterceptor {

    /** Session attribute holding the username of the logged-in admin. */
    public static final String SESSION_USER_ATTRIBUTE = "ldAdminUser";

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod()) || loggedInUser(request) != null) {
            return true;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"Authentication required\"}");
        return false;
    }

    /** @return the username of the logged-in admin, or null */
    public static String loggedInUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return null;
        }
        Object user = session.getAttribute(SESSION_USER_ATTRIBUTE);
        return user instanceof String username ? username : null;
    }
}
