package server.exports;

import java.time.LocalDate;

public interface ExecutionExportService {

    ExecutionExportResult export(LocalDate from, LocalDate to);
}
