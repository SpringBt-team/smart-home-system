package server.exports.internal;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ExecutionCsvRowProcessorTest {

    private static final Instant REQUESTED = Instant.parse("2026-03-10T10:00:00Z");

    private final ExecutionCsvRowProcessor processor = new ExecutionCsvRowProcessor();

    @Test
    void processWhenExecutionIsCompletedShouldCalculateDuration() {
        ExecutionRecord item = executionRecord("owner@example.com", REQUESTED.plusMillis(1500));

        ExecutionCsvRow row = processor.process(item);

        assertThat(row).isNotNull();
        assertThat(row.durationMs()).isEqualTo(1500);
        assertThat(row.deviceName()).isEqualTo("Лампа");
        assertThat(row.commandName()).isEqualTo("turn_on");
        assertThat(row.userEmail()).isEqualTo("owner@example.com");
        assertThat(row.status()).isEqualTo("SUCCESS");
    }

    @Test
    void processWhenExecutionIsNotCompletedShouldFilterItOut() {
        ExecutionRecord item = executionRecord("owner@example.com", null);

        assertThat(processor.process(item)).isNull();
    }

    @Test
    void processWhenUserIsUnknownShouldUseEmptyEmail() {
        ExecutionRecord item = executionRecord(null, REQUESTED.plusSeconds(1));

        ExecutionCsvRow row = processor.process(item);

        assertThat(row).isNotNull();
        assertThat(row.userEmail()).isEmpty();
    }

    @Test
    void fieldsShouldFollowHeaderOrder() {
        ExecutionCsvRow row = processor.process(executionRecord("owner@example.com", REQUESTED.plusSeconds(2)));

        assertThat(row).isNotNull();
        assertThat(row.fields()).hasSameSizeAs(ExecutionCsvRow.HEADER);
        assertThat(row.fields()[1]).isEqualTo("Лампа");
        assertThat(row.fields()[7]).isEqualTo(2000L);
    }

    private static ExecutionRecord executionRecord(String email, Instant completedAt) {
        return new ExecutionRecord(UUID.randomUUID(), "Лампа", "turn_on", email, "SUCCESS", REQUESTED, completedAt);
    }
}
