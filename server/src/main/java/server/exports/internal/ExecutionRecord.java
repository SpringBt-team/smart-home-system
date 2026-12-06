package server.exports.internal;

import java.time.Instant;
import java.util.UUID;

record ExecutionRecord(
        UUID id,
        String deviceName,
        String commandName,
        String userEmail,
        String status,
        Instant requestedAt,
        Instant completedAt) {
}
