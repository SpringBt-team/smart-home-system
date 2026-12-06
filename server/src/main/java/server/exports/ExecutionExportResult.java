package server.exports;

public record ExecutionExportResult(
        long jobExecutionId,
        String status,
        long readCount,
        long writtenCount,
        long filteredCount,
        long commitCount,
        String file) {
}
