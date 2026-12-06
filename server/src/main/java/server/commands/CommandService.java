package server.commands;
import java.util.List;
import java.util.UUID;

public interface CommandService {
    CommandResponse create(UUID deviceId, String name, String argsSchema, RequiredRole requiredRole);
    List<CommandResponse> findAllByDevice(UUID deviceId, RequiredRole requiredRole);
    void update(UUID deviceId, UUID commandId, String argsSchema, RequiredRole requiredRole);
    void delete(UUID deviceId, UUID commandId);
}
