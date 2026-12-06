package server.exports.internal;

import java.time.Instant;

record ExecutionTiming(Instant requestedAt, Instant completedAt, long durationMs) {
}
