package server.logging;

import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.annotation.Order;
import server.audit.internal.AuditLoggingAspect;
import server.metrics.PerformanceMonitoringAspect;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static server.logging.CorrelationTraceAspect.TRACE_KEY;

class CorrelationTraceAspectTest {

    private final CorrelationTraceAspect aspect = new CorrelationTraceAspect();
    private final ProceedingJoinPoint joinPoint = mock(ProceedingJoinPoint.class);

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void manageTraceId_WhenNoTraceId_ShouldGenerateShortIdDuringCallAndRemoveAfter() throws Throwable {
        List<String> seen = new ArrayList<>();
        when(joinPoint.proceed()).thenAnswer(invocation -> {
            seen.add(MDC.get(TRACE_KEY));
            return "result";
        });

        Object result = aspect.manageTraceId(joinPoint);

        assertThat(result).isEqualTo("result");
        assertThat(seen).singleElement().asString().matches("[0-9a-f]{8}");
        assertThat(MDC.get(TRACE_KEY)).isNull();
    }

    @Test
    void manageTraceId_WhenTraceIdExists_ShouldKeepItAndNotRemoveIt() throws Throwable {
        MDC.put(TRACE_KEY, "existing1");
        List<String> seen = new ArrayList<>();
        when(joinPoint.proceed()).thenAnswer(invocation -> {
            seen.add(MDC.get(TRACE_KEY));
            return null;
        });

        aspect.manageTraceId(joinPoint);

        assertThat(seen).containsExactly("existing1");
        assertThat(MDC.get(TRACE_KEY)).isEqualTo("existing1");
    }

    @Test
    void manageTraceId_WhenCallsAreNested_ShouldShareOneIdAndInnerCallMustNotClearIt() throws Throwable {
        ProceedingJoinPoint inner = mock(ProceedingJoinPoint.class);
        List<String> seen = new ArrayList<>();
        when(inner.proceed()).thenAnswer(invocation -> {
            seen.add(MDC.get(TRACE_KEY));
            return null;
        });
        when(joinPoint.proceed()).thenAnswer(invocation -> {
            seen.add(MDC.get(TRACE_KEY));
            aspect.manageTraceId(inner);
            seen.add(MDC.get(TRACE_KEY));
            return null;
        });

        aspect.manageTraceId(joinPoint);

        assertThat(seen).hasSize(3).containsOnly(seen.getFirst());
        assertThat(MDC.get(TRACE_KEY)).isNull();
    }

    @Test
    void manageTraceId_WhenTargetThrows_ShouldRemoveTraceIdAndRethrow() throws Throwable {
        IllegalStateException failure = new IllegalStateException("boom");
        when(joinPoint.proceed()).thenThrow(failure);

        assertThatThrownBy(() -> aspect.manageTraceId(joinPoint)).isSameAs(failure);

        assertThat(MDC.get(TRACE_KEY)).isNull();
    }

    @Test
    void aspectOrder_ShouldRunTraceFirstThenMonitoringThenAudit() {
        int trace = orderOf(CorrelationTraceAspect.class);
        int monitoring = orderOf(PerformanceMonitoringAspect.class);
        int audit = orderOf(AuditLoggingAspect.class);

        assertThat(trace).isLessThan(monitoring);
        assertThat(monitoring).isLessThan(audit);
    }

    private static int orderOf(Class<?> aspectType) {
        Order order = AnnotationUtils.findAnnotation(aspectType, Order.class);
        assertThat(order).isNotNull();
        return order.value();
    }
}
