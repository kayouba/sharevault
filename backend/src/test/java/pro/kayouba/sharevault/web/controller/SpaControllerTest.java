package pro.kayouba.sharevault.web.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import pro.kayouba.sharevault.config.ClockConfig;
import pro.kayouba.sharevault.security.JwtProperties;
import pro.kayouba.sharevault.security.JwtService;
import pro.kayouba.sharevault.security.SecurityConfig;

@WebMvcTest(SpaController.class)
@Import({SecurityConfig.class, JwtService.class, ClockConfig.class})
@EnableConfigurationProperties(JwtProperties.class)
class SpaControllerTest {

    @Autowired
    private MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {"/login", "/register", "/documents", "/documents/42", "/s/un-token"})
    void angularRoutesAreServedToAnonymousVisitors(String path) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void responsesCarryTheBrowserSecurityHeaders() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(header().string("Content-Security-Policy", SecurityConfig.CONTENT_SECURITY_POLICY))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().exists("Permissions-Policy"));
    }

    @Test
    void headRequestsFromUptimeMonitorsAreAllowed() throws Exception {
        mvc.perform(head("/login")).andExpect(status().isOk());
    }

    @Test
    void headOnTheApiStaysProtected() throws Exception {
        mvc.perform(head("/api/documents")).andExpect(status().isUnauthorized());
    }

    @Test
    void apiStaysProtected() throws Exception {
        mvc.perform(get("/api/documents")).andExpect(status().isUnauthorized());
    }
}
