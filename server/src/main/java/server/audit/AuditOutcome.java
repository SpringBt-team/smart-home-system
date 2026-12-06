package server.audit;

public record AuditOutcome(String result, boolean success, String errorType, String errorMessage) {
}
