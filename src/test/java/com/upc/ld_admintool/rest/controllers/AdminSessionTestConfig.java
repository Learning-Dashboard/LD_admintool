package com.upc.ld_admintool.rest.controllers;

import com.upc.ld_admintool.rest.auth.AdminSessionInterceptor;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Sends every MockMvc request of a controller test with a logged-in admin
 * session, so the tests reach the controllers past AdminSessionInterceptor.
 */
@TestConfiguration
public class AdminSessionTestConfig {

    public static final String TEST_ADMIN = "test-admin";

    @Bean
    MockMvcBuilderCustomizer adminSessionCustomizer() {
        return builder -> builder.defaultRequest(MockMvcRequestBuilders.get("/")
                .sessionAttr(AdminSessionInterceptor.SESSION_USER_ATTRIBUTE, TEST_ADMIN));
    }
}
