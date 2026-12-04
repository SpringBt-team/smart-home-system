package server.metrics;

import com.springbt.smarthome.common.metrics.Monitored;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.Timer;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.Collection;

@Aspect
@Order(2)
@Component
public class PerformanceMonitoringAspect {

    public static final String METRIC_NAME = "smarthome.operation.duration";
    public static final String RESULT_SIZE_METRIC_NAME = "smarthome.operation.result.size";

    private final MeterRegistry meterRegistry;

    public PerformanceMonitoringAspect(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    @Around("@annotation(monitored)")
    public Object recordExecutionTime(ProceedingJoinPoint joinPoint, Monitored monitored) throws Throwable {
        Timer.Sample sample = Timer.start(meterRegistry);
        try {
            Object result = joinPoint.proceed();
            recordResultSize(joinPoint, result);
            return result;
        } finally {
            sample.stop(Timer.builder(METRIC_NAME)
                    .description("Тривалість виконання важких операцій")
                    .tags(operationTags(joinPoint))
                    .register(meterRegistry));
        }
    }

    private void recordResultSize(ProceedingJoinPoint joinPoint, Object result) {
        if (result instanceof Collection<?> collection) {
            DistributionSummary.builder(RESULT_SIZE_METRIC_NAME)
                    .description("Кількість елементів у результаті важких операцій читання")
                    .baseUnit("items")
                    .tags(operationTags(joinPoint))
                    .register(meterRegistry)
                    .record(collection.size());
        }
    }

    private Tags operationTags(ProceedingJoinPoint joinPoint) {
        return Tags.of(
                "class", joinPoint.getSignature().getDeclaringType().getSimpleName(),
                "method", joinPoint.getSignature().getName());
    }
}
