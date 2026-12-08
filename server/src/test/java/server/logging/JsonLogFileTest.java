package server.logging;

import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import server.support.IntegrationTest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@IntegrationTest
class JsonLogFileTest {

    private static final Logger LOG = LoggerFactory.getLogger(JsonLogFileTest.class);

    private static final Path LOG_FILE = Path.of("logs", "application.log");

    @Test
    void fileLogShouldBeJsonWithMaskedSecretsAndTraceId() throws IOException {
        String marker = "json-log-" + UUID.randomUUID();
        MDC.put(CorrelationTraceAspect.TRACE_KEY, "abcd1234");
        try {
            LOG.info("{} login password=hunter2 token=\"abc.def.ghi\"", marker);
        } finally {
            MDC.remove(CorrelationTraceAspect.TRACE_KEY);
        }

        List<String> lines = Files.readAllLines(LOG_FILE);
        String entry = lines.stream()
                .filter(line -> line.contains(marker))
                .findFirst()
                .orElseThrow();

        assertThat(entry).startsWith("{").endsWith("}");
        assertThat(entry).contains("\"@timestamp\":", "\"level\":\"INFO\"", "\"message\":", "\"traceId\":\"abcd1234\"");
        assertThat(entry).contains("password=***");
        assertThat(entry).contains("token=\\\"***\\\"");
        assertThat(entry).doesNotContain("hunter2").doesNotContain("abc.def.ghi");
    }
}
