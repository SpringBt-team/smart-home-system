package server.exports.internal;

import java.util.UUID;

record ExecutionCsvRow(
        UUID id,
        String deviceName,
        String commandName,
        String userEmail,
        String status,
        ExecutionTiming timing) {

    static final String[] HEADER = {
            "id", "device", "command", "user", "status", "requested_at", "completed_at", "duration_ms"};

    long durationMs() {
        return timing.durationMs();
    }

    Object[] fields() {
        return new Object[]{id, deviceName, commandName, userEmail, status,
                timing.requestedAt(), timing.completedAt(), timing.durationMs()};
    }
}
