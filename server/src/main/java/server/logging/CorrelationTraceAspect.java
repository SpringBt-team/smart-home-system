package server.logging;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.MDC;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Aspect
@Order(1)
@Component
public class CorrelationTraceAspect {

    public static final String TRACE_KEY = "traceId";
    private static final int TRACE_ID_LENGTH = 8;

    @Around("within(server..*Controller) || within(server..*Service) || within(server..*ServiceImpl)")
    public Object manageTraceId(ProceedingJoinPoint joinPoint) throws Throwable {
        boolean isInitiator = MDC.get(TRACE_KEY) == null;
        if (isInitiator) {
            MDC.put(TRACE_KEY, UUID.randomUUID().toString().substring(0, TRACE_ID_LENGTH));
        }
        try {
            return joinPoint.proceed();
        } finally {
            if (isInitiator) {
                MDC.remove(TRACE_KEY);
            }
        }
    }
}
