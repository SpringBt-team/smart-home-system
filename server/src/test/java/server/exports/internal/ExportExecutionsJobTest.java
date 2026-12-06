package server.exports.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.test.JobOperatorTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import server.commands.Command;
import server.commands.CommandRepository;
import server.devices.Device;
import server.devices.DeviceRepository;
import server.executions.CommandExecution;
import server.executions.CommandExecutionRepository;
import server.executions.ExecutionStatus;
import server.support.ApiScenario;
import server.support.IntegrationTest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@SpringBatchTest
class ExportExecutionsJobTest {

    private static final String DAY = "2026-03-10";
    private static final Instant IN_PERIOD = Instant.parse("2026-03-10T10:00:00Z");
    private static final Instant BEFORE_PERIOD = Instant.parse("2026-03-09T23:59:59Z");
    private static final Instant AFTER_PERIOD = Instant.parse("2026-03-11T00:00:00Z");

    @TempDir
    Path tempDir;

    @Autowired
    private JobOperatorTestUtils jobOperatorTestUtils;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private DeviceRepository deviceRepository;

    @Autowired
    private CommandRepository commandRepository;

    @Autowired
    private CommandExecutionRepository executionRepository;

    @Test
    void job_ShouldWriteFinishedExecutionsOfPeriodAndFilterUnfinishedOnes() throws Exception {
        Fixture fixture = createFixture("Кухня, лампа");
        executionRepository.saveAll(List.of(
                finished(fixture, IN_PERIOD),
                finished(fixture, IN_PERIOD.plusSeconds(60)),
                finished(fixture, IN_PERIOD.plusSeconds(120)),
                pending(fixture, IN_PERIOD.plusSeconds(180)),
                finished(fixture, BEFORE_PERIOD),
                finished(fixture, AFTER_PERIOD)));
        Path file = tempDir.resolve("export.csv");

        JobExecution execution = jobOperatorTestUtils.startJob(parameters(DAY, DAY, file));

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        StepExecution step = stepsOf(execution).getFirst();
        assertThat(step.getReadCount()).isEqualTo(4);
        assertThat(step.getWriteCount()).isEqualTo(3);
        assertThat(step.getFilterCount()).isEqualTo(1);
        List<String> lines = Files.readAllLines(file);
        assertThat(lines).hasSize(4);
        assertThat(lines.getFirst()).isEqualTo(String.join(",", ExecutionCsvRow.HEADER));
        assertThat(lines.subList(1, 4)).allSatisfy(line -> assertThat(line)
                .contains("\"Кухня, лампа\"")
                .contains("turn_on")
                .contains("SUCCESS"));
    }

    @Test
    void job_WhenPeriodHasManyExecutions_ShouldReadThemInSeveralChunks() throws Exception {
        Fixture fixture = createFixture("Масова лампа");
        List<CommandExecution> executions = new ArrayList<>();
        for (int i = 0; i < 2500; i++) {
            executions.add(finished(fixture, IN_PERIOD.plusSeconds(i)));
        }
        executionRepository.saveAll(executions);
        Path file = tempDir.resolve("large.csv");

        JobExecution execution = jobOperatorTestUtils.startJob(parameters(DAY, DAY, file));

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        StepExecution step = stepsOf(execution).getFirst();
        assertThat(step.getReadCount()).isEqualTo(2500);
        assertThat(step.getWriteCount()).isEqualTo(2500);
        assertThat(step.getCommitCount()).isGreaterThanOrEqualTo(3);
        assertThat(Files.readAllLines(file)).hasSize(2501);
    }

    @Test
    void job_WhenRunTwiceForSamePeriod_ShouldOverwriteFileWithoutDuplicates() throws Exception {
        Fixture fixture = createFixture("Повторна лампа");
        executionRepository.saveAll(List.of(finished(fixture, IN_PERIOD), finished(fixture, IN_PERIOD.plusSeconds(5))));
        Path file = tempDir.resolve("repeat.csv");

        JobExecution first = jobOperatorTestUtils.startJob(parameters(DAY, DAY, file));
        JobExecution second = jobOperatorTestUtils.startJob(parameters(DAY, DAY, file));

        assertThat(first.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(second.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(Files.readAllLines(file)).hasSize(3);
    }

    @Test
    void job_WhenPeriodHasNoExecutions_ShouldWriteOnlyHeader() throws Exception {
        Path file = tempDir.resolve("empty.csv");

        JobExecution execution = jobOperatorTestUtils.startJob(parameters("2020-01-01", "2020-01-02", file));

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        assertThat(stepsOf(execution).getFirst().getWriteCount()).isZero();
        assertThat(Files.readAllLines(file)).containsExactly(String.join(",", ExecutionCsvRow.HEADER));
    }

    @Test
    void job_WhenOutputPathIsNotWritable_ShouldFail() throws Exception {
        Path notADirectory = Files.createFile(tempDir.resolve("file.txt"));

        JobExecution execution = jobOperatorTestUtils.startJob(
                parameters(DAY, DAY, notADirectory.resolve("export.csv")));

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.FAILED);
    }

    private JobParameters parameters(String from, String to, Path file) {
        return jobOperatorTestUtils.getUniqueJobParametersBuilder()
                .addString(ExportExecutionsJobConfiguration.PARAM_FROM, from)
                .addString(ExportExecutionsJobConfiguration.PARAM_TO, to)
                .addString(ExportExecutionsJobConfiguration.PARAM_OUTPUT_FILE, file.toString())
                .toJobParameters();
    }

    private static List<StepExecution> stepsOf(JobExecution execution) {
        assertThat(execution.getStepExecutions()).hasSize(1);
        return List.copyOf(execution.getStepExecutions());
    }

    private Fixture createFixture(String deviceName) throws Exception {
        ApiScenario scenario = new ApiScenario(mockMvc, jdbc);
        String token = scenario.ownerToken();
        UUID deviceId = scenario.createDevice(token, scenario.ownerId(), deviceName);
        UUID commandId = scenario.createCommand(token, deviceId, "turn_on");
        return new Fixture(deviceRepository.findById(deviceId).orElseThrow(),
                commandRepository.findById(commandId).orElseThrow());
    }

    private static CommandExecution pending(Fixture fixture, Instant requestedAt) {
        return new CommandExecution(fixture.command(), fixture.device(), null, Map.of(), requestedAt);
    }

    private static CommandExecution finished(Fixture fixture, Instant requestedAt) {
        return pending(fixture, requestedAt)
                .transitionTo(ExecutionStatus.RUNNING)
                .transitionTo(ExecutionStatus.SUCCESS);
    }

    private record Fixture(Device device, Command command) {
    }
}
