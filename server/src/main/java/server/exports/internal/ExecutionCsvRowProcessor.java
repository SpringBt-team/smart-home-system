package server.exports.internal;

import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
class ExecutionCsvRowProcessor implements ItemProcessor<ExecutionRecord, ExecutionCsvRow> {

    private static final String UNKNOWN_USER = "";

    @Override
    public ExecutionCsvRow process(ExecutionRecord item) {
        if (item.completedAt() == null) {
            return null;
        }
        return new ExecutionCsvRow(
                item.id(),
                item.deviceName(),
                item.commandName(),
                item.userEmail() == null ? UNKNOWN_USER : item.userEmail(),
                item.status(),
                new ExecutionTiming(
                        item.requestedAt(),
                        item.completedAt(),
                        Duration.between(item.requestedAt(), item.completedAt()).toMillis()));
    }
}
