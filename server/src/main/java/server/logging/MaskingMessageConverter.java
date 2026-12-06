package server.logging;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MaskingMessageConverter extends ClassicConverter {

    private static final Pattern SENSITIVE_KEY = Pattern.compile(
            "(?i)\\b(?:passwordHash|password|token)\\b\"?\\s*[:=]\\s*"
    );
    private static final List<Pattern> VALUE_PATTERNS = List.of(
            Pattern.compile("\"[^\"\\\\]*+(?:\\\\.[^\"\\\\]*+)*+\""),
            Pattern.compile("'[^'\\\\]*+(?:\\\\.[^'\\\\]*+)*+'"),
            Pattern.compile("[^\\s,;}]++")
    );

    @Override
    public String convert(ILoggingEvent event) {
        String message = event.getFormattedMessage();
        if (message == null) {
            return null;
        }

        return maskSensitiveFields(message);
    }

    private String maskSensitiveFields(String message) {
        Matcher key = SENSITIVE_KEY.matcher(message);
        StringBuilder masked = new StringBuilder();
        int copiedUpTo = 0;
        while (key.find()) {
            int valueStart = key.end();
            int valueEnd = valueEnd(message, valueStart);
            if (valueEnd < 0) {
                continue;
            }
            masked.append(message, copiedUpTo, valueStart).append(mask(message.charAt(valueStart)));
            copiedUpTo = valueEnd;
            key.region(valueEnd, message.length());
        }
        return masked.append(message, copiedUpTo, message.length()).toString();
    }

    private static int valueEnd(String message, int valueStart) {
        for (Pattern pattern : VALUE_PATTERNS) {
            Matcher value = pattern.matcher(message).region(valueStart, message.length());
            if (value.lookingAt()) {
                return value.end();
            }
        }
        return -1;
    }

    private static String mask(char firstCharacter) {
        return switch (firstCharacter) {
            case '"' -> "\"***\"";
            case '\'' -> "'***'";
            default -> "***";
        };
    }
}
