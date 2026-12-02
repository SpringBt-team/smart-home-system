package server.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import server.devices.AccessGrantedEvent;
import server.devices.AccessRole;
import server.support.IntegrationTest;
import server.support.SeedData;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@RecordApplicationEvents
@ExtendWith(OutputCaptureExtension.class)
class AccessNotificationFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ApplicationEvents events;

    @Test
    void grantAccess_ShouldPublishEventAndNotifyGrantee(CapturedOutput output) throws Exception {
        String ownerToken = bearerToken(SeedData.OWNER_EMAIL);
        UUID ownerId = userId(SeedData.OWNER_EMAIL);
        UUID deviceId = createOwnedDevice(ownerToken, ownerId);

        mockMvc.perform(post("/api/devices/{id}/accesses", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + SeedData.GUEST_EMAIL + "\",\"role\":\"GUEST\",\"grantedById\":\"" + ownerId + "\"}"))
                .andExpect(status().isCreated());

        assertThat(events.stream(AccessGrantedEvent.class)).containsExactly(new AccessGrantedEvent(
                deviceId, "Notification Lamp", SeedData.GUEST_EMAIL, AccessRole.GUEST, SeedData.OWNER_EMAIL));
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(output.getAll())
                .contains("-> " + SeedData.GUEST_EMAIL + ": Вам надано доступ GUEST до пристрою «Notification Lamp»"));
    }

    private UUID createOwnedDevice(String token, UUID ownerId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/devices")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .header("X-User-Id", ownerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Notification Lamp\",\"type\":\"LAMP\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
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
