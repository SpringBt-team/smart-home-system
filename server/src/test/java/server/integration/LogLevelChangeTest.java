package server.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import server.support.IntegrationTest;
import server.support.SeedData;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class LogLevelChangeTest {

    private static final String LOGGER_NAME = "server.executions";

    private static final String EMPTY_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":false}";
    private static final String DEBUG_MESSAGE = "Виконання команди";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Value("${actuator.admin.username}")
    private String adminUsername;

    @Value("${actuator.admin.password}")
    private String adminPassword;

    @Test
    void changeLevelToDebugShouldMakeDiagnosticMessagesAppear(CapturedOutput output) throws Exception {
        String ownerToken = bearerToken();
        UUID ownerId = userId(SeedData.OWNER_EMAIL);
        UUID deviceId = createDevice(ownerToken, ownerId, "Log Level Lamp");
        UUID commandId = createCommand(ownerToken, deviceId, "turn_on", EMPTY_SCHEMA);

        try {
            executeCommand(ownerToken, ownerId, deviceId, commandId);
            assertThat(output.getOut()).doesNotContain(DEBUG_MESSAGE);

            changeLevel("{\"configuredLevel\":\"DEBUG\"}");
            mockMvc.perform(get("/actuator/loggers/{name}", LOGGER_NAME).with(httpBasic(adminUsername, adminPassword)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.configuredLevel").value("DEBUG"));

            executeCommand(ownerToken, ownerId, deviceId, commandId);
            assertThat(output.getOut().lines().filter(line -> line.contains(DEBUG_MESSAGE)))
                    .anyMatch(line -> line.contains("DEBUG"));
        } finally {
            changeLevel("{\"configuredLevel\":null}");
        }
    }

    @Test
    void changeLevelWhenAnonymousShouldReturnUnauthorizedAndKeepLevel() throws Exception {
        mockMvc.perform(post("/actuator/loggers/{name}", LOGGER_NAME)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"configuredLevel\":\"DEBUG\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/actuator/loggers/{name}", LOGGER_NAME).with(httpBasic(adminUsername, adminPassword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.effectiveLevel").value("INFO"));
    }

    private void changeLevel(String body) throws Exception {
        mockMvc.perform(post("/actuator/loggers/{name}", LOGGER_NAME)
                        .with(httpBasic(adminUsername, adminPassword))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNoContent());
    }

    private void executeCommand(String token, UUID ownerId, UUID deviceId, UUID commandId) throws Exception {
        mockMvc.perform(post(executionPath(deviceId, commandId))
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .header("X-User-Id", ownerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"args\":{}}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    private UUID createDevice(String token, UUID ownerId, String name) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/devices")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .header("X-User-Id", ownerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"type\":\"LAMP\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    private UUID createCommand(String token, UUID deviceId, String name, String schema) throws Exception {
        String body = "{\"name\":\"" + name + "\",\"argsSchema\":\""
                + schema.replace("\"", "\\\"") + "\",\"requiredRole\":\"OWNER\"}";
        MvcResult result = mockMvc.perform(post("/api/devices/{deviceId}/commands", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    private String executionPath(UUID deviceId, UUID commandId) {
        return "/api/devices/" + deviceId + "/commands/" + commandId + "/executions";
    }

    private String bearerToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + SeedData.OWNER_EMAIL
                                + "\",\"password\":\"" + SeedData.PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return "Bearer " + JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private UUID userId(String email) {
        return jdbc.sql("select id from users where email = ?")
                .param(email).query(UUID.class).single();
    }
}
