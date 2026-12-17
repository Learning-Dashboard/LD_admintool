package com.upc.ld_admintool.rest.auth;

import com.upc.ld_admintool.domain.services.WizardService;
import com.upc.ld_admintool.rest.DTO.WizardStatusDTO;
import com.upc.ld_admintool.rest.controllers.WizardController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(WizardController.class)
@DisplayName("AdminSessionInterceptor - the API needs an admin session")
class AdminSessionInterceptorTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private WizardService wizardService;

    @Test
    @DisplayName("API calls without a session answer 401")
    void withoutSession() throws Exception {
        mockMvc.perform(get("/api/wizard/status"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Authentication required"));

        verifyNoInteractions(wizardService);
    }

    @Test
    @DisplayName("A session without a logged-in admin answers 401")
    void sessionWithoutAdmin() throws Exception {
        mockMvc.perform(get("/api/wizard/status").session(new MockHttpSession()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("API calls with an admin session reach the controller")
    void withAdminSession() throws Exception {
        when(wizardService.getWizardStatus()).thenReturn(new WizardStatusDTO(true, true, true, true, true));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(AdminSessionInterceptor.SESSION_USER_ATTRIBUTE, "alice");

        mockMvc.perform(get("/api/wizard/status").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasProjects").value(true));
    }

    @Test
    @DisplayName("CORS preflight requests are not blocked")
    void preflight() throws Exception {
        mockMvc.perform(options("/api/wizard/status"))
                .andExpect(status().isOk());
    }
}
