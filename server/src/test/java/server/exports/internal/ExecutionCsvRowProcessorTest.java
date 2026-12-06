package server.exports.internal;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ExecutionCsvRowProcessorTest {

    private static final Instant REQUESTED = Instant.parse("2026-03-10T10:00:00Z");

    private final ExecutionCsvRowProcessor processor = new ExecutionCsvRowProcessor();

    @Test
    void process_WhenExecutionIsCompleted_ShouldCalculateDuration() {
        ExecutionRecord record = record("owner@example.com", REQUESTED.plusMillis(1500));

        ExecutionCsvRow row = processor.process(record);

        assertThat(row).isNotNull();
        assertThat(row.durationMs()).isEqualTo(1500);
        assertThat(row.deviceName()).isEqualTo("Лампа");
        assertThat(row.commandName()).isEqualTo("turn_on");
        assertThat(row.userEmail()).isEqualTo("owner@example.com");
        assertThat(row.status()).isEqualTo("SUCCESS");
    }

    @Test
    void process_WhenExecutionIsNotCompleted_ShouldFilterItOut() {
        ExecutionRecord record = record("owner@example.com", null);

        assertThat(processor.process(record)).isNull();
    }

    @Test
    void process_WhenUserIsUnknown_ShouldUseEmptyEmail() {
        ExecutionRecord record = record(null, REQUESTED.plusSeconds(1));

        ExecutionCsvRow row = processor.process(record);

        assertThat(row).isNotNull();
        assertThat(row.userEmail()).isEmpty();
    }

    @Test
    void fields_ShouldFollowHeaderOrder() {
        ExecutionCsvRow row = processor.process(record("owner@example.com", REQUESTED.plusSeconds(2)));

        assertThat(row).isNotNull();
        assertThat(row.fields()).hasSameSizeAs(ExecutionCsvRow.HEADER);
        assertThat(row.fields()[1]).isEqualTo("Лампа");
        assertThat(row.fields()[7]).isEqualTo(2000L);
    }

    private static ExecutionRecord record(String email, Instant completedAt) {
        return new ExecutionRecord(UUID.randomUUID(), "Лампа", "turn_on", email, "SUCCESS", REQUESTED, completedAt);
    }
}
