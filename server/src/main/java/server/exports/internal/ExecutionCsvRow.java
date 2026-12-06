package server.exports.internal;

import java.time.Instant;
import java.util.UUID;

record ExecutionCsvRow(
        UUID id,
        String deviceName,
        String commandName,
        String userEmail,
        String status,
        Instant requestedAt,
        Instant completedAt,
        long durationMs) {

    static final String[] HEADER = {
            "id", "device", "command", "user", "status", "requested_at", "completed_at", "duration_ms"};

    Object[] fields() {
        return new Object[]{id, deviceName, commandName, userEmail, status, requestedAt, completedAt, durationMs};
    }
}
