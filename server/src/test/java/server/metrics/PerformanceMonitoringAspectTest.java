package server.metrics;

import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.Signature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static server.metrics.PerformanceMonitoringAspect.METRIC_NAME;
import static server.metrics.PerformanceMonitoringAspect.RESULT_SIZE_METRIC_NAME;

class PerformanceMonitoringAspectTest {

    private final MeterRegistry registry = new SimpleMeterRegistry();
    private final PerformanceMonitoringAspect aspect = new PerformanceMonitoringAspect(registry);
    private final ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);

    @BeforeEach
    void stubSignature() {
        Signature signature = mock(Signature.class);
        when(signature.getDeclaringType()).thenReturn(SampleService.class);
        when(signature.getName()).thenReturn("findAll");
        when(joinPoint.getSignature()).thenReturn(signature);
    }

    @Test
    void recordExecutionTimeWhenResultIsCollectionShouldRecordTimerAndResultSize() throws Throwable {
        when(joinPoint.proceed()).thenReturn(List.of("a", "b", "c"));

        Object result = aspect.recordExecutionTime(joinPoint, null);

        assertThat(result).isEqualTo(List.of("a", "b", "c"));
        Timer timer = registry.get(METRIC_NAME).tag("class", "SampleService").tag("method", "findAll").timer();
        assertThat(timer.count()).isEqualTo(1);
        DistributionSummary summary = registry.get(RESULT_SIZE_METRIC_NAME).tag("method", "findAll").summary();
        assertThat(summary.count()).isEqualTo(1);
        assertThat(summary.max()).isEqualTo(3.0);
    }

    @Test
    void recordExecutionTimeWhenResultIsNotCollectionShouldRecordOnlyTimer() throws Throwable {
        when(joinPoint.proceed()).thenReturn("single");

        aspect.recordExecutionTime(joinPoint, null);

        assertThat(registry.find(METRIC_NAME).timers()).hasSize(1);
        assertThat(registry.find(RESULT_SIZE_METRIC_NAME).summaries()).isEmpty();
    }

    @Test
    void recordExecutionTimeWhenTargetThrowsShouldRecordTimerAndRethrow() throws Throwable {
        IllegalStateException failure = new IllegalStateException("boom");
        when(joinPoint.proceed()).thenThrow(failure);

        assertThatThrownBy(() -> aspect.recordExecutionTime(joinPoint, null)).isSameAs(failure);

        assertThat(registry.get(METRIC_NAME).timer().count()).isEqualTo(1);
        assertThat(registry.find(RESULT_SIZE_METRIC_NAME).summaries()).isEmpty();
    }

    static class SampleService {
        List<String> findAll() {
            return List.of("a", "b", "c");
        }
    }
}
