package server.exports.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import server.exports.ExecutionExportResult;
import server.exports.ExecutionExportService;

import java.nio.file.Path;
import java.time.LocalDate;
import java.util.UUID;

@Service
class ExecutionExportServiceImpl implements ExecutionExportService {

    private static final Logger log = LoggerFactory.getLogger(ExecutionExportServiceImpl.class);

    private final JobOperator jobOperator;
    private final Job exportExecutionsJob;
    private final Path directory;

    ExecutionExportServiceImpl(
            JobOperator jobOperator,
            Job exportExecutionsJob,
            @Value("${smarthome.export.directory}") String directory) {
        this.jobOperator = jobOperator;
        this.exportExecutionsJob = exportExecutionsJob;
        this.directory = Path.of(directory);
    }

    @Override
    public ExecutionExportResult export(LocalDate from, LocalDate to) {
        Path file = directory.resolve("executions_%s_%s.csv".formatted(from, to));
        JobParameters parameters = new JobParametersBuilder()
                .addString(ExportExecutionsJobConfiguration.PARAM_FROM, from.toString())
                .addString(ExportExecutionsJobConfiguration.PARAM_TO, to.toString())
                .addString(ExportExecutionsJobConfiguration.PARAM_OUTPUT_FILE, file.toString())
                .addString(ExportExecutionsJobConfiguration.PARAM_RUN_ID, UUID.randomUUID().toString())
                .toJobParameters();
        JobExecution execution = launch(parameters);
        StepExecution step = execution.getStepExecutions().iterator().next();
        ExecutionExportResult result = new ExecutionExportResult(
                execution.getId(),
                execution.getStatus().name(),
                step.getReadCount(),
                step.getWriteCount(),
                step.getFilterCount(),
                step.getCommitCount(),
                file.toString());
        log.info("Експорт виконань команд за {} – {}: статус {}, прочитано {}, записано {}, відфільтровано {}, файл {}",
                from, to, result.status(), result.readCount(), result.writtenCount(), result.filteredCount(), file);
        return result;
    }

    private JobExecution launch(JobParameters parameters) {
        try {
            return jobOperator.start(exportExecutionsJob, parameters);
        } catch (JobExecutionException e) {
            throw new IllegalStateException("Не вдалося запустити експорт виконань команд", e);
        }
    }
}
