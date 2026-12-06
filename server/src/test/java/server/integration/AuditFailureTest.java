package server.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import server.support.IntegrationTest;
import server.support.SeedData;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class AuditFailureTest {

    private static final String EMPTY_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":false}";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @BeforeEach
    void cleanAuditLog() {
        jdbc.sql("delete from audit_log").update();
    }

    @Test
    void duplicateCommandShouldReturn409AndAuditFailure() throws Exception {
        String ownerToken = bearerToken(SeedData.OWNER_EMAIL);
        UUID ownerId = userId(SeedData.OWNER_EMAIL);
        UUID deviceId = createDevice(ownerToken, ownerId, "Audit Duplicate Lamp");
        createCommand(ownerToken, deviceId, "turn_on", EMPTY_SCHEMA, "OWNER");

        mockMvc.perform(post("/api/devices/{deviceId}/commands", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(commandJson("turn_on", EMPTY_SCHEMA, "OWNER")))
                .andExpect(status().isConflict());

        Map<String, Object> row = jdbc.sql("select * from audit_log where action = 'CREATE_COMMAND' and success = false")
                .query().singleRow();
        assertThat(row)
                .containsEntry("error_type", "server.commands.CommandAlreadyExistsException")
                .containsEntry("username", SeedData.OWNER_EMAIL);
    }

    @Test
    void invalidArgsShouldRollBackBusinessDataButKeepAuditRow() throws Exception {
        String ownerToken = bearerToken(SeedData.OWNER_EMAIL);
        UUID ownerId = userId(SeedData.OWNER_EMAIL);
        UUID deviceId = createDevice(ownerToken, ownerId, "Audit Brightness Lamp");
        UUID commandId = createCommand(ownerToken, deviceId, "set_brightness",
                "{\"type\":\"object\",\"properties\":{\"brightness\":{\"type\":\"integer\",\"minimum\":0,\"maximum\":100}},\"required\":[\"brightness\"],\"additionalProperties\":false}",
                "OWNER");

        mockMvc.perform(post("/api/devices/{deviceId}/commands/{commandId}/executions", deviceId, commandId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .header("X-User-Id", ownerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"args\":{\"brightness\":101}}"))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.sql("select count(*) from command_executions").query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("select count(*) from audit_log where action = 'EXECUTE_COMMAND' and success = false")
                .query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void guestCreatesCommandShouldReturn403AndAuditDenied() throws Exception {
        String ownerToken = bearerToken(SeedData.OWNER_EMAIL);
        String guestToken = bearerToken(SeedData.GUEST_EMAIL);
        UUID ownerId = userId(SeedData.OWNER_EMAIL);
        UUID deviceId = createDevice(ownerToken, ownerId, "Audit Guest Lamp");

        mockMvc.perform(post("/api/devices/{deviceId}/commands", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, guestToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(commandJson("guest_command", EMPTY_SCHEMA, "OWNER")))
                .andExpect(status().isForbidden());

        assertThat(jdbc.sql("select error_type from audit_log where action = 'CREATE_COMMAND' and success = false")
                .query(String.class).single()).contains("Denied");
    }

    @Test
    void registerExistingEmailShouldReturn409AndAuditFailure() throws Exception {
        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + SeedData.OWNER_EMAIL + "\",\"password\":\""
                                + SeedData.PASSWORD + "\",\"name\":\"Duplicate User\"}"))
                .andExpect(status().isConflict());

        assertThat(jdbc.sql("select arguments from audit_log where action = 'REGISTER_USER' and success = false")
                .query(String.class).single()).isEqualTo("[hidden]");
        assertThat(jdbc.sql("select count(*) from audit_log where arguments like ? or result like ? or error_message like ?")
                .params("%" + SeedData.PASSWORD + "%", "%" + SeedData.PASSWORD + "%", "%" + SeedData.PASSWORD + "%")
                .query(Integer.class).single()).isZero();
    }

    @Test
    void grantAccessTwiceShouldReturn409AndAuditFailure() throws Exception {
        String ownerToken = bearerToken(SeedData.OWNER_EMAIL);
        UUID ownerId = userId(SeedData.OWNER_EMAIL);
        UUID deviceId = createDevice(ownerToken, ownerId, "Audit Access Lamp");
        String grantJson = "{\"email\":\"" + SeedData.GUEST_EMAIL + "\",\"role\":\"GUEST\",\"grantedById\":\"" + ownerId + "\"}";

        mockMvc.perform(post("/api/devices/{id}/accesses", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(grantJson))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/devices/{id}/accesses", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(grantJson))
                .andExpect(status().isConflict());

        assertThat(jdbc.sql("select count(*) from audit_log where action = 'GRANT_ACCESS' and success = false")
                .query(Integer.class).single()).isEqualTo(1);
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

    private UUID createCommand(String token, UUID deviceId, String name, String argsSchema, String role)
            throws Exception {
        MvcResult result = mockMvc.perform(post("/api/devices/{deviceId}/commands", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(commandJson(name, argsSchema, role)))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    private String commandJson(String name, String argsSchema, String role) {
        return "{\"name\":\"" + name + "\",\"argsSchema\":\""
                + argsSchema.replace("\"", "\\\"") + "\",\"requiredRole\":\"" + role + "\"}";
    }

    private String bearerToken(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + SeedData.PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return "Bearer " + JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private UUID userId(String email) {
        return jdbc.sql("select id from users where email = ?")
                .param(email).query(UUID.class).single();
    }
}
