package server.exports.internal;

import org.springframework.boot.actuate.endpoint.InvalidEndpointRequestException;
import org.springframework.boot.actuate.endpoint.annotation.Endpoint;
import org.springframework.boot.actuate.endpoint.annotation.WriteOperation;
import org.springframework.stereotype.Component;
import server.exports.ExecutionExportResult;
import server.exports.ExecutionExportService;

import java.time.LocalDate;

@Component
@Endpoint(id = "executionexport")
public class ExecutionExportEndpoint {

    private final ExecutionExportService exportService;

    ExecutionExportEndpoint(ExecutionExportService exportService) {
        this.exportService = exportService;
    }

    @WriteOperation
    public ExecutionExportResult export(LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new InvalidEndpointRequestException(
                    "Дата початку не може бути пізнішою за дату завершення", "Некоректний період");
        }
        return exportService.export(from, to);
    }
}
