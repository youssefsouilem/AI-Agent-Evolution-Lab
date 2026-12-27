package com.aiagentlab.benchmark.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.aiagentlab.benchmark.support.TestAgentConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Avec SECURITY_ENABLED=true : sans jeton 401, avec jeton valide 200, Swagger toujours ouvert. */
@SpringBootTest(properties = "security.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestAgentConfig.class)
class SecurityTest {

    @Autowired MockMvc mvc;

    @Test
    void withoutTokenIsRefused() throws Exception {
        mvc.perform(get("/api/benchmarks")).andExpect(status().isUnauthorized());
    }

    @Test
    void swaggerStaysOpen() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void userTokenIsAccepted() throws Exception {
        mvc.perform(get("/api/benchmarks")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk());
    }

    @Test
    void tokenWithoutRoleIsForbidden() throws Exception {
        mvc.perform(get("/api/benchmarks").with(jwt())).andExpect(status().isForbidden());
    }
}
