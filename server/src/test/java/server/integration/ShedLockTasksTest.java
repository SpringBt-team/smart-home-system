package server.integration;

import com.jayway.jsonpath.JsonPath;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import server.scheduling.ExecutionDailyStatsTask;
import server.scheduling.ExecutionRetentionTask;
import server.scheduling.OrphanDeviceReportTask;
import server.support.IntegrationTest;
import server.support.SeedData;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class ShedLockTasksTest {

    private static final String EMPTY_SCHEMA = "{\"type\":\"object\",\"additionalProperties\":false}";

    @Autowired
    private LockProvider lockProvider;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ExecutionRetentionTask retentionTask;

    @Autowired
    private ExecutionDailyStatsTask dailyStatsTask;

    @Autowired
    private OrphanDeviceReportTask orphanDeviceReportTask;

    @BeforeEach
    void clearLocksAndStats() {
        jdbc.sql("delete from shedlock").update();
        jdbc.sql("delete from execution_daily_stats").update();
    }

    @Test
    void lockWhenTakenByTwoNodesShouldGoToFirstOnlyUntilUnlocked() {
        Optional<SimpleLock> first = lockProvider.lock(
                new LockConfiguration(Instant.now(), "TestLock", Duration.ofMinutes(1), Duration.ZERO));
        Optional<SimpleLock> second = lockProvider.lock(
                new LockConfiguration(Instant.now(), "TestLock", Duration.ofMinutes(1), Duration.ZERO));

        assertThat(first).isPresent();
        assertThat(second).isEmpty();

        first.get().unlock();

        Optional<SimpleLock> afterUnlock = lockProvider.lock(
                new LockConfiguration(Instant.now(), "TestLock", Duration.ofMinutes(1), Duration.ZERO));
        assertThat(afterUnlock).isPresent();
        afterUnlock.get().unlock();
    }

    @Test
    void purgeOldExecutionsShouldDeleteOnlyExecutionsCompletedLongAgo() throws Exception {
        String ownerToken = bearerToken();
        UUID ownerId = userId(SeedData.OWNER_EMAIL);
        UUID deviceId = createDevice(ownerToken, ownerId, "Retention Lamp");
        UUID commandId = createCommand(ownerToken, deviceId, "turn_on");
        UUID oldExecutionId = execute(ownerToken, ownerId, deviceId, commandId);
        UUID freshExecutionId = execute(ownerToken, ownerId, deviceId, commandId);
        jdbc.sql("update command_executions set completed_at = ? where id = ?")
                .params(Timestamp.from(Instant.now().minus(Duration.ofDays(40))), oldExecutionId).update();

        retentionTask.purgeOldExecutions();

        assertThat(jdbc.sql("select count(*) from command_executions where id = ?")
                .param(oldExecutionId).query(Integer.class).single()).isZero();
        assertThat(jdbc.sql("select count(*) from command_executions where id = ?")
                .param(freshExecutionId).query(Integer.class).single()).isEqualTo(1);
    }

    @Test
    void aggregateYesterdayShouldCountByStatusWithoutDuplicates() throws Exception {
        String ownerToken = bearerToken();
        UUID ownerId = userId(SeedData.OWNER_EMAIL);
        UUID deviceId = createDevice(ownerToken, ownerId, "Daily Stats Lamp");
        UUID commandId = createCommand(ownerToken, deviceId, "turn_on");
        ZoneId zone = ZoneId.of("Europe/Kyiv");
        LocalDate yesterday = LocalDate.now(zone).minusDays(1);
        Timestamp yesterdayNoon = Timestamp.from(yesterday.atTime(12, 0).atZone(zone).toInstant());
        for (String executionStatus : List.of("SUCCESS", "SUCCESS", "FAILED")) {
            UUID executionId = execute(ownerToken, ownerId, deviceId, commandId);
            jdbc.sql("update command_executions set requested_at = ?, status = ? where id = ?")
                    .params(yesterdayNoon, executionStatus, executionId).update();
        }

        dailyStatsTask.aggregateYesterday();
        jdbc.sql("delete from shedlock").update();
        dailyStatsTask.aggregateYesterday();

        List<Map<String, Object>> rows = jdbc.sql(
                        "select status, total from execution_daily_stats where stat_date = ? order by status")
                .param(yesterday).query().listOfRows();
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0)).containsEntry("status", "FAILED");
        assertThat(((Number) rows.get(0).get("total")).longValue()).isEqualTo(1);
        assertThat(rows.get(1)).containsEntry("status", "SUCCESS");
        assertThat(((Number) rows.get(1).get("total")).longValue()).isEqualTo(2);
    }

    @Test
    void reportDevicesWithoutOwnerShouldWarnAboutOrphanOnly(CapturedOutput output) throws Exception {
        mockMvc.perform(post("/api/devices")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Orphan Lamp\",\"type\":\"LAMP\"}"))
                .andExpect(status().isCreated());

        orphanDeviceReportTask.reportDevicesWithoutOwner();

        String warning = output.getOut().lines()
                .filter(line -> line.contains("Пристрої без власника"))
                .reduce((first, last) -> last).orElseThrow();
        assertThat(warning).contains("Orphan Lamp").doesNotContain(SeedData.SEED_DEVICE_NAME);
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

    private UUID createCommand(String token, UUID deviceId, String name) throws Exception {
        String body = "{\"name\":\"" + name + "\",\"argsSchema\":\""
                + EMPTY_SCHEMA.replace("\"", "\\\"") + "\",\"requiredRole\":\"OWNER\"}";
        MvcResult result = mockMvc.perform(post("/api/devices/{deviceId}/commands", deviceId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    private UUID execute(String token, UUID ownerId, UUID deviceId, UUID commandId) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/devices/{deviceId}/commands/{commandId}/executions",
                                deviceId, commandId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .header("X-User-Id", ownerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"args\":{}}"))
                .andExpect(status().isAccepted())
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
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
