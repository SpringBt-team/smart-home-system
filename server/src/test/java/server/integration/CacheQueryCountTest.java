package server.integration;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import server.support.IntegrationTest;
import server.support.SeedData;

import java.util.Arrays;
import java.util.UUID;
import java.util.function.Predicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class CacheQueryCountTest {

    private static final String ALL_DEVICES_QUERY = "SELECT DISTINCT d FROM Device d LEFT JOIN FETCH d.accesses";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Test
    void deviceList_ShouldHitDatabaseOnceAndReloadAfterRename() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        String ownerToken = bearerToken(SeedData.OWNER_EMAIL);
        UUID ownerId = userId(SeedData.OWNER_EMAIL);
        UUID deviceId = createDevice(ownerToken, ownerId);

        getDevices(ownerToken);
        getDevices(ownerToken);
        getDevices(ownerToken);
        assertThat(executions(statistics, CacheQueryCountTest::isAllDevicesQuery)).isEqualTo(1);

        mockMvc.perform(put("/api/devices/{id}", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Кеш-лампа 2\"}"))
                .andExpect(status().isOk());
        getDevices(ownerToken);
        getDevices(ownerToken);
        assertThat(executions(statistics, CacheQueryCountTest::isAllDevicesQuery)).isEqualTo(2);
    }

    @Test
    void journal_ShouldHitDatabaseOnceAndReloadAfterExecution() throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        String ownerToken = bearerToken(SeedData.OWNER_EMAIL);
        UUID ownerId = userId(SeedData.OWNER_EMAIL);
        UUID deviceId = createDevice(ownerToken, ownerId);
        UUID commandId = createCommand(ownerToken, deviceId);

        getJournal(ownerToken, deviceId);
        getJournal(ownerToken, deviceId);
        assertThat(executions(statistics, CacheQueryCountTest::isJournalQuery)).isEqualTo(1);

        mockMvc.perform(post("/api/devices/{id}/commands/{commandId}/executions", deviceId, commandId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .header("X-User-Id", ownerId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"args\":{}}"))
                .andExpect(status().isAccepted());
        getJournal(ownerToken, deviceId);
        getJournal(ownerToken, deviceId);
        assertThat(executions(statistics, CacheQueryCountTest::isJournalQuery)).isEqualTo(2);
    }

    private long executions(Statistics statistics, Predicate<String> queryMatcher) {
        return Arrays.stream(statistics.getQueries())
                .filter(queryMatcher)
                .mapToLong(query -> statistics.getQueryStatistics(query).getExecutionCount())
                .sum();
    }

    private static boolean isAllDevicesQuery(String query) {
        return query.equals(ALL_DEVICES_QUERY);
    }

    private static boolean isJournalQuery(String query) {
        return query.contains("JOIN FETCH e.command") && query.contains("e.device.id = :deviceId");
    }

    private void getDevices(String token) throws Exception {
        mockMvc.perform(get("/api/devices").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());
    }

    private void getJournal(String token, UUID deviceId) throws Exception {
        mockMvc.perform(get("/api/devices/{id}/executions", deviceId).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());
    }

    private UUID createDevice(String token, UUID ownerId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/devices")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .header("X-User-Id", ownerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Кеш-лампа\",\"type\":\"LAMP\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    private UUID createCommand(String token, UUID deviceId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/devices/{id}/commands", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"turn_on\",\"argsSchema\":\"{}\",\"requiredRole\":\"GUEST\"}"))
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
