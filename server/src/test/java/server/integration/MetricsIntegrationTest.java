package server.integration;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import server.support.ApiScenario;
import server.support.IntegrationTest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class MetricsIntegrationTest {

    private static final String TIMER_NAME = "smarthome.operation.duration";
    private static final String COUNTER_NAME = "smarthome.commands.executed";
    private static final String GAUGE_NAME = "smarthome.devices.count";
    private static final String SUMMARY_NAME = "smarthome.operation.result.size";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private MeterRegistry meterRegistry;

    @Value("${actuator.admin.username}")
    private String adminUsername;

    @Value("${actuator.admin.password}")
    private String adminPassword;

    @Test
    void deviceList_ShouldRecordOperationTimerAndExposeItThroughActuator() throws Exception {
        ApiScenario scenario = new ApiScenario(mockMvc, jdbc);
        String token = scenario.ownerToken();
        scenario.createDevice(token, scenario.ownerId(), "Metrics Lamp");

        mockMvc.perform(get("/api/devices").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());

        assertThat(meterRegistry.find(TIMER_NAME).tag("class", "DeviceServiceImpl").timers()).isNotEmpty();
        mockMvc.perform(get("/actuator/metrics/" + TIMER_NAME).with(httpBasic(adminUsername, adminPassword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(TIMER_NAME))
                .andExpect(jsonPath("$.availableTags[?(@.tag=='method')]").exists());
    }

    @Test
    void deviceList_ShouldRecordResultSizeDistribution() throws Exception {
        ApiScenario scenario = new ApiScenario(mockMvc, jdbc);
        String token = scenario.ownerToken();
        scenario.createDevice(token, scenario.ownerId(), "Summary Lamp");

        mockMvc.perform(get("/api/devices").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk());

        assertThat(meterRegistry.find(SUMMARY_NAME).tag("class", "DeviceServiceImpl").summaries())
                .isNotEmpty()
                .allSatisfy(summary -> assertThat(summary.max()).isGreaterThanOrEqualTo(1.0));
    }

    @Test
    void deviceCount_ShouldGrowWhenDeviceIsCreatedAndBeVisibleThroughActuator() throws Exception {
        ApiScenario scenario = new ApiScenario(mockMvc, jdbc);
        String token = scenario.ownerToken();
        double before = meterRegistry.get(GAUGE_NAME).gauge().value();

        scenario.createDevice(token, scenario.ownerId(), "Gauge Lamp");

        assertThat(meterRegistry.get(GAUGE_NAME).gauge().value() - before).isEqualTo(1.0);
        mockMvc.perform(get("/actuator/metrics/" + GAUGE_NAME).with(httpBasic(adminUsername, adminPassword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.measurements[0].statistic").value("VALUE"));
    }

    @Test
    void executeCommand_ShouldIncrementExecutedCounterByStatus() throws Exception {
        ApiScenario scenario = new ApiScenario(mockMvc, jdbc);
        String token = scenario.ownerToken();
        UUID ownerId = scenario.ownerId();
        UUID deviceId = scenario.createDevice(token, ownerId, "Counter Lamp");
        UUID commandId = scenario.createCommand(token, deviceId, "turn_on");
        double before = executedCount();

        scenario.executeCommand(token, ownerId, deviceId, commandId);
        scenario.executeCommand(token, ownerId, deviceId, commandId);

        assertThat(executedCount() - before).isEqualTo(2.0);
    }

    @Test
    void metrics_WhenAnonymous_ShouldReturnUnauthorized() throws Exception {
        mockMvc.perform(get("/actuator/metrics"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void metrics_WhenAdmin_ShouldListMeterNames() throws Exception {
        mockMvc.perform(get("/actuator/metrics").with(httpBasic(adminUsername, adminPassword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.names").isArray());
    }

    private double executedCount() {
        return meterRegistry.find(COUNTER_NAME).counters().stream().mapToDouble(Counter::count).sum();
    }
}
