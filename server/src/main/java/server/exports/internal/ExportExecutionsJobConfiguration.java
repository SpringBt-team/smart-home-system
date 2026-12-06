package server.exports.internal;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.database.JdbcPagingItemReader;
import org.springframework.batch.infrastructure.item.database.Order;
import org.springframework.batch.infrastructure.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.infrastructure.item.file.FlatFileItemWriter;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Configuration(proxyBeanMethods = false)
class ExportExecutionsJobConfiguration {

    static final String JOB_NAME = "exportExecutionsJob";
    static final String PARAM_FROM = "from";
    static final String PARAM_TO = "to";
    static final String PARAM_OUTPUT_FILE = "outputFile";
    static final String PARAM_RUN_ID = "runId";

    private static final int CHUNK_SIZE = 1000;
    private static final String SELECT_CLAUSE =
            "id, device_name, command_name, user_email, status, requested_at, completed_at";
    private static final String FROM_CLAUSE = """
            (SELECT e.id AS id, d.name AS device_name, c.name AS command_name, u.email AS user_email,
                    e.status AS status, e.requested_at AS requested_at, e.completed_at AS completed_at
             FROM command_executions e
             JOIN command c ON c.id = e.command_id
             JOIN devices d ON d.id = e.device_id
             LEFT JOIN users u ON u.id = e.executed_by_id) journal""";
    private static final String WHERE_CLAUSE = "requested_at >= :from AND requested_at < :to";

    @Bean
    Job exportExecutionsJob(JobRepository jobRepository, Step exportExecutionsStep) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(exportExecutionsStep)
                .build();
    }

    @Bean
    Step exportExecutionsStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            JdbcPagingItemReader<ExecutionRecord> executionRecordReader,
            ExecutionCsvRowProcessor executionCsvRowProcessor,
            FlatFileItemWriter<ExecutionCsvRow> executionCsvWriter) {
        return new StepBuilder("exportExecutionsStep", jobRepository)
                .<ExecutionRecord, ExecutionCsvRow>chunk(CHUNK_SIZE)
                .reader(executionRecordReader)
                .processor(executionCsvRowProcessor)
                .writer(executionCsvWriter)
                .transactionManager(transactionManager)
                .build();
    }

    @Bean
    @StepScope
    JdbcPagingItemReader<ExecutionRecord> executionRecordReader(
            DataSource dataSource,
            @Value("#{jobParameters['" + PARAM_FROM + "']}") String from,
            @Value("#{jobParameters['" + PARAM_TO + "']}") String to) throws Exception {
        Map<String, Order> sortKeys = new LinkedHashMap<>();
        sortKeys.put("requested_at", Order.ASCENDING);
        sortKeys.put("id", Order.ASCENDING);
        return new JdbcPagingItemReaderBuilder<ExecutionRecord>()
                .name("executionRecordReader")
                .dataSource(dataSource)
                .selectClause(SELECT_CLAUSE)
                .fromClause(FROM_CLAUSE)
                .whereClause(WHERE_CLAUSE)
                .sortKeys(sortKeys)
                .parameterValues(Map.of(
                        "from", startOfDay(LocalDate.parse(from)),
                        "to", startOfDay(LocalDate.parse(to).plusDays(1))))
                .pageSize(CHUNK_SIZE)
                .rowMapper(ExportExecutionsJobConfiguration::mapRow)
                .build();
    }

    @Bean
    @StepScope
    FlatFileItemWriter<ExecutionCsvRow> executionCsvWriter(
            @Value("#{jobParameters['" + PARAM_OUTPUT_FILE + "']}") String outputFile) {
        return new FlatFileItemWriterBuilder<ExecutionCsvRow>()
                .name("executionCsvWriter")
                .resource(new FileSystemResource(outputFile))
                .encoding("UTF-8")
                .shouldDeleteIfExists(true)
                .headerCallback(writer -> writer.write(String.join(",", ExecutionCsvRow.HEADER)))
                .delimited()
                .delimiter(",")
                .quoteCharacter("\"")
                .fieldExtractor(ExecutionCsvRow::fields)
                .build();
    }

    private static OffsetDateTime startOfDay(LocalDate date) {
        return date.atStartOfDay().atOffset(ZoneOffset.UTC);
    }

    private static ExecutionRecord mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new ExecutionRecord(
                rs.getObject("id", UUID.class),
                rs.getString("device_name"),
                rs.getString("command_name"),
                rs.getString("user_email"),
                rs.getString("status"),
                toInstant(rs.getObject("requested_at", OffsetDateTime.class)),
                toInstant(rs.getObject("completed_at", OffsetDateTime.class)));
    }

    private static Instant toInstant(OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }
}
