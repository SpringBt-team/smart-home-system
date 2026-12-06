package server.integration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import server.scheduling.DatabasePingTask;
import server.scheduling.EntityCountsTask;
import server.scheduling.SystemDiagnosticsTask;
import server.support.IntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class ScheduledTasksTest {

    @Autowired
    private SystemDiagnosticsTask systemDiagnosticsTask;

    @Autowired
    private EntityCountsTask entityCountsTask;

    @Autowired
    private DatabasePingTask databasePingTask;

    @Autowired
    private ScheduledAnnotationBeanPostProcessor scheduledProcessor;

    @Test
    void scheduledTasksShouldHaveSixTasksInSchedulingPackage() {
        assertThat(scheduledProcessor.getScheduledTasks().stream()
                .filter(task -> task.toString().startsWith("server.scheduling."))
                .count()).isEqualTo(6);
    }

    @Test
    void systemDiagnosticsShouldLogNodeDiagnostics(CapturedOutput output) {
        systemDiagnosticsTask.logSystemDiagnostics();

        assertThat(output).contains("Діагностика вузла");
    }

    @Test
    void entityCountsShouldLogCounters(CapturedOutput output) {
        entityCountsTask.logEntityCounts();

        assertThat(output).contains("Лічильники");
    }

    @Test
    void databasePingShouldLogActiveConnection(CapturedOutput output) {
        databasePingTask.pingDatabase();

        assertThat(output).contains("Перевірка БД: з'єднання активне");
    }
}
