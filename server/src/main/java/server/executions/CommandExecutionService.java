package server.executions;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public interface CommandExecutionService {

    CommandExecutionResponse execute(UUID deviceId, UUID commandId, UUID userId, Map<String, Object> args);

    List<CommandExecutionResponse> findJournal(UUID deviceId, UUID userId);

    CommandExecutionResponse findById(UUID deviceId, UUID executionId);

    CommandExecutionResponse changeStatus(UUID deviceId, UUID executionId, ExecutionStatus status);

    void delete(UUID deviceId, UUID executionId);
}
