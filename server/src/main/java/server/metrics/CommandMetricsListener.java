package server.metrics;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import server.executions.CommandExecutedEvent;

@Component
class CommandMetricsListener {

    static final String METRIC_NAME = "smarthome.commands.executed";

    private final MeterRegistry meterRegistry;

    CommandMetricsListener(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @TransactionalEventListener(fallbackExecution = true)
    void onCommandExecuted(CommandExecutedEvent event) {
        Counter.builder(METRIC_NAME)
                .description("Кількість виконаних команд за статусом")
                .tag("status", event.status().name())
                .register(meterRegistry)
                .increment();
    }
}
