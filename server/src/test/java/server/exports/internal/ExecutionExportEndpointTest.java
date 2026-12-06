package server.exports.internal;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import server.support.ApiScenario;
import server.support.IntegrationTest;
import server.support.SeedData;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@TestPropertySource(properties = "smarthome.export.directory=build/test-exports")
class ExecutionExportEndpointTest {

    private static final String PATH = "/actuator/executionexport";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Value("${actuator.admin.username}")
    private String adminUsername;

    @Value("${actuator.admin.password}")
    private String adminPassword;

    @Test
    void export_WhenAdmin_ShouldRunJobAndCreateCsvFile() throws Exception {
        ApiScenario scenario = new ApiScenario(mockMvc, jdbc);
        String token = scenario.ownerToken();
        UUID ownerId = scenario.ownerId();
        UUID deviceId = scenario.createDevice(token, ownerId, "Export Lamp");
        UUID commandId = scenario.createCommand(token, deviceId, "turn_on");
        scenario.executeCommand(token, ownerId, deviceId, commandId);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        MvcResult result = mockMvc.perform(post(PATH)
                        .with(httpBasic(adminUsername, adminPassword))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(today, today)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.writtenCount").value(1))
                .andReturn();

        String fileName = JsonPath.read(result.getResponse().getContentAsString(), "$.file");
        Path file = Path.of(fileName);
        List<String> lines = Files.readAllLines(file);
        assertThat(lines).hasSize(2);
        assertThat(lines.get(1)).contains("Export Lamp").contains("turn_on").contains(SeedData.OWNER_EMAIL);
    }

    @Test
    void export_WhenAnonymous_ShouldReturnUnauthorized() throws Exception {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(body(today, today)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void export_WhenBusinessUser_ShouldReturnUnauthorized() throws Exception {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        mockMvc.perform(post(PATH)
                        .with(httpBasic(SeedData.OWNER_EMAIL, SeedData.PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(today, today)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void export_WhenStartIsAfterEnd_ShouldReturnBadRequest() throws Exception {
        mockMvc.perform(post(PATH)
                        .with(httpBasic(adminUsername, adminPassword))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(LocalDate.of(2026, 3, 11), LocalDate.of(2026, 3, 10))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void export_WhenParametersAreMissing_ShouldReturnBadRequest() throws Exception {
        mockMvc.perform(post(PATH)
                        .with(httpBasic(adminUsername, adminPassword))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    private static String body(LocalDate from, LocalDate to) {
        return "{\"from\":\"" + from + "\",\"to\":\"" + to + "\"}";
    }
}
