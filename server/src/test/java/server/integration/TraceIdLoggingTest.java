package server.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import server.logging.CorrelationTraceAspect;
import server.support.ApiScenario;
import server.support.IntegrationTest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class TraceIdLoggingTest {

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
    void requestShouldPrintTraceIdInServiceLogLinesAndClearItAfterwards(CapturedOutput output) throws Exception {
        ApiScenario scenario = new ApiScenario(mockMvc, jdbc);
        String token = scenario.ownerToken();
        UUID ownerId = scenario.ownerId();
        UUID deviceId = scenario.createDevice(token, ownerId, "Trace Lamp");
        UUID commandId = scenario.createCommand(token, deviceId, "turn_on");

        try {
            changeLevel("{\"configuredLevel\":\"DEBUG\"}");
            scenario.executeCommand(token, ownerId, deviceId, commandId);

            assertThat(output.getOut().lines().filter(line -> line.contains(DEBUG_MESSAGE)))
                    .isNotEmpty()
                    .allMatch(line -> line.matches(".*\\[[0-9a-f]{8}] DEBUG .*"));
            assertThat(MDC.get(CorrelationTraceAspect.TRACE_KEY)).isNull();
        } finally {
            changeLevel("{\"configuredLevel\":null}");
        }
    }

    private void changeLevel(String body) throws Exception {
        mockMvc.perform(post(loggerPath())
                        .with(httpBasic(adminUsername, adminPassword))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNoContent());
    }

    private static String loggerPath() {
        return "/actuator/loggers/server.executions";
    }
}
