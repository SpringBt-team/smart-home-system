package server.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import server.support.IntegrationTest;
import server.support.SeedData;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class ReadAccessControlTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void strangerCannotReadDeviceDataThroughRest() throws Exception {
        UUID deviceId = seedDeviceId();
        String strangerToken = login(SeedData.STRANGER_EMAIL);

        mockMvc.perform(get("/api/devices/{id}", deviceId).header(HttpHeaders.AUTHORIZATION, strangerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/devices/{id}/accesses", deviceId).header(HttpHeaders.AUTHORIZATION, strangerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/devices/{id}/commands", deviceId).header(HttpHeaders.AUTHORIZATION, strangerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/devices/{id}/executions", deviceId).header(HttpHeaders.AUTHORIZATION, strangerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void deviceListContainsOnlyDevicesOfCurrentUser() throws Exception {
        mockMvc.perform(get("/api/devices").header(HttpHeaders.AUTHORIZATION, login(SeedData.GUEST_EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(hasItem(SeedData.SEED_DEVICE_NAME)));

        mockMvc.perform(get("/api/devices").header(HttpHeaders.AUTHORIZATION, login(SeedData.STRANGER_EMAIL)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].name").value(not(hasItem(SeedData.SEED_DEVICE_NAME))));
    }

    @Test
    void guestSeesOnlyOwnRecordsInJournalAndCannotDeleteThem() throws Exception {
        UUID deviceId = seedDeviceId();
        String ownerToken = login(SeedData.OWNER_EMAIL);
        String guestToken = login(SeedData.GUEST_EMAIL);
        UUID commandId = createCommand(ownerToken, deviceId);
        UUID ownerExecutionId = execute(ownerToken, deviceId, commandId);
        execute(guestToken, deviceId, commandId);

        mockMvc.perform(get("/api/devices/{id}/executions", deviceId).header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/devices/{id}/executions", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, guestToken)
                        .param("userId", userId(SeedData.OWNER_EMAIL).toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].executedByEmail").value(SeedData.GUEST_EMAIL));

        mockMvc.perform(delete("/api/devices/{id}/executions/{executionId}", deviceId, ownerExecutionId)
                        .header(HttpHeaders.AUTHORIZATION, guestToken))
                .andExpect(status().isForbidden());
        assertThat(executionCount(deviceId)).isEqualTo(2);

        mockMvc.perform(delete("/api/devices/{id}/executions/{executionId}", deviceId, ownerExecutionId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isNoContent());
        assertThat(executionCount(deviceId)).isEqualTo(1);
    }

    @Test
    void guestSeesOnlyGuestCommandsThroughRest() throws Exception {
        UUID deviceId = seedDeviceId();
        String ownerToken = login(SeedData.OWNER_EMAIL);
        createCommand(ownerToken, deviceId);
        mockMvc.perform(post("/api/devices/{id}/commands", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"set_mode\",\"argsSchema\":\"{}\",\"requiredRole\":\"OWNER\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/devices/{id}/commands", deviceId).header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/devices/{id}/commands", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, login(SeedData.GUEST_EMAIL))
                        .param("requiredRole", "OWNER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("turn_on"));
    }

    @Test
    void rejectedCommandKeepsReasonInJournal() throws Exception {
        UUID deviceId = seedDeviceId();
        String ownerToken = login(SeedData.OWNER_EMAIL);
        String commandBody = mockMvc.perform(post("/api/devices/{id}/commands", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"set_mode\",\"argsSchema\":\"{}\",\"requiredRole\":\"GUEST\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID commandId = UUID.fromString(JsonPath.read(commandBody, "$.id"));

        mockMvc.perform(post("/api/devices/{id}/commands/{commandId}/executions", deviceId, commandId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"args\":{\"mode\":\"turbo\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.message").value(containsString("mode")));
        assertThat(jdbc.sql("select message from command_executions where device_id = ?")
                .param(deviceId).query(String.class).single()).contains("mode");
    }

    @Test
    void userProfileIsVisibleOnlyToItsOwner() throws Exception {
        UUID ownerId = userId(SeedData.OWNER_EMAIL);
        String ownerToken = login(SeedData.OWNER_EMAIL);
        String guestToken = login(SeedData.GUEST_EMAIL);

        mockMvc.perform(get("/api/users/{id}", ownerId).header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(SeedData.OWNER_EMAIL));
        mockMvc.perform(get("/api/users/{id}", ownerId).header(HttpHeaders.AUTHORIZATION, guestToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users/{userId}/devices", ownerId).header(HttpHeaders.AUTHORIZATION, guestToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users/{userId}/devices", ownerId).header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk());
    }

    @Test
    void usersCannotBeChangedOrDeletedThroughPublicApi() throws Exception {
        UUID guestId = userId(SeedData.GUEST_EMAIL);
        String ownerToken = login(SeedData.OWNER_EMAIL);
        int initialCount = userCount();

        mockMvc.perform(put("/api/users/{id}", guestId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hacked\"}"))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(delete("/api/users/{id}", guestId).header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isMethodNotAllowed());
        mockMvc.perform(get("/api/users").header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isMethodNotAllowed());

        assertThat(userCount()).isEqualTo(initialCount);
        assertThat(jdbc.sql("select name from users where id = ?").param(guestId).query(String.class).single())
                .isNotEqualTo("Hacked");
    }

    private UUID createCommand(String token, UUID deviceId) throws Exception {
        String body = mockMvc.perform(post("/api/devices/{id}/commands", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"turn_on\",\"argsSchema\":\"{}\",\"requiredRole\":\"GUEST\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    private UUID execute(String token, UUID deviceId, UUID commandId) throws Exception {
        String body = mockMvc.perform(post("/api/devices/{id}/commands/{commandId}/executions", deviceId, commandId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"args\":{}}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JsonPath.read(body, "$.id"));
    }

    private String login(String email) throws Exception {
        String body = mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + SeedData.PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.accessToken");
    }

    private UUID seedDeviceId() {
        return jdbc.sql("select id from devices where name = ?")
                .param(SeedData.SEED_DEVICE_NAME).query(UUID.class).single();
    }

    private UUID userId(String email) {
        return jdbc.sql("select id from users where email = ?").param(email).query(UUID.class).single();
    }

    private int userCount() {
        return jdbc.sql("select count(*) from users").query(Integer.class).single();
    }

    private int executionCount(UUID deviceId) {
        return jdbc.sql("select count(*) from command_executions where device_id = ?")
                .param(deviceId).query(Integer.class).single();
    }
}
