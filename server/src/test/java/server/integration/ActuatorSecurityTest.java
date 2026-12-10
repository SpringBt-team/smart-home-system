package server.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.web.servlet.MockMvc;
import server.support.IntegrationTest;
import server.support.SeedData;

import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class ActuatorSecurityTest {

    private static final String ADMIN = "admin";
    @Value("${actuator.admin.password}")
    private String adminPassword;

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthWhenAnonymousShouldReturnUpWithoutDetails() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void healthWhenAdminShouldShowComponents() throws Exception {
        mockMvc.perform(get("/actuator/health").with(httpBasic(ADMIN, adminPassword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components").exists());
    }

    @Test
    void infoWhenAnonymousShouldReturnAppAndBuildInfo() throws Exception {
        mockMvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value("Smart Home System"))
                .andExpect(jsonPath("$.app.description").value("Система керування розумним домом"))
                .andExpect(jsonPath("$.build.version").exists());
    }

    @Test
    void loggersWhenAnonymousShouldReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/actuator/loggers"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loggersWhenWrongPasswordShouldReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/actuator/loggers").with(httpBasic(ADMIN, "wrong-password")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loggersWhenBusinessUserShouldReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/actuator/loggers").with(httpBasic(SeedData.OWNER_EMAIL, SeedData.PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loggersWhenAdminShouldReturnOk() throws Exception {
        mockMvc.perform(get("/actuator/loggers").with(httpBasic(ADMIN, adminPassword)))
                .andExpect(status().isOk());
    }

    @Test
    void envWhenAdminShouldNotBeAvailableBecauseNotExposed() throws Exception {
        mockMvc.perform(get("/actuator/env").with(httpBasic(ADMIN, adminPassword)))
                .andExpect(status().is(not(200)));
    }

    @Test
    void businessApiWhenAnonymousShouldStillRequireToken() throws Exception {
        mockMvc.perform(get("/api/devices"))
                .andExpect(status().isUnauthorized());
    }
}
