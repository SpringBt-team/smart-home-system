package server.commands.internal;
import com.springbt.smarthome.common.audit.AuditAction;
import com.springbt.smarthome.common.metrics.Monitored;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import server.commands.Command;
import server.commands.CommandRepository;
import server.commands.CommandService;
import server.commands.CommandNotFoundException;
import server.commands.CommandResponse;
import server.commands.RequiredRole;
import server.devices.DeviceNotFoundException;
import server.devices.DeviceRepository;

import server.commands.CommandAlreadyExistsException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static server.cache.CacheNames.*;

@Service
class CommandServiceImpl implements CommandService {

    private final CommandRepository commandRepository;
    private final DeviceRepository deviceRepository;
    private final Clock clock;

    CommandServiceImpl(CommandRepository commandRepository, DeviceRepository deviceRepository, Clock clock) {
        this.commandRepository = commandRepository;
        this.deviceRepository = deviceRepository;
        this.clock = clock;
    }

    @Override
    @PreAuthorize("@deviceAccessChecker.isOwner(#deviceId, authentication)")
    @AuditAction(action = "CREATE_COMMAND")
    @CacheEvict(value = {DEVICE_COMMANDS, DEVICE_JOURNALS}, allEntries = true)
    public CommandResponse create(UUID deviceId, String name, String argsSchema, RequiredRole requiredRole) {
        var device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new DeviceNotFoundException(deviceId));
        if (commandRepository.existsByDeviceIdAndName(deviceId, name)) {
            throw new CommandAlreadyExistsException(deviceId, name);
        }

        Command command = new Command(
                device,
                name,
                argsSchema,
                requiredRole,
                Instant.now(clock)
        );
        try {
            return CommandResponse.from(commandRepository.save(command));
        } catch (DataIntegrityViolationException e) {
            // another request created the same name between the check and the save
            CommandAlreadyExistsException exception = new CommandAlreadyExistsException(deviceId, name);
            exception.initCause(e);
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    @Monitored
    @Cacheable(value = DEVICE_COMMANDS, key = "#deviceId + ':' + (#requiredRole == null ? 'ALL' : #requiredRole.name())")
    public List<CommandResponse> findAllByDevice(UUID deviceId, RequiredRole requiredRole) {
        if (!deviceRepository.existsById(deviceId)) {
            throw new DeviceNotFoundException(deviceId);
        }
        List<Command> commands = requiredRole == null
                ? commandRepository.findByDeviceIdOrderByNameAsc(deviceId)
                : commandRepository.findByDeviceIdAndRequiredRoleOrderByNameAsc(deviceId, requiredRole);
        return commands.stream().map(CommandResponse::from).toList();
    }

    @Override
    @PreAuthorize("@deviceAccessChecker.isOwner(#deviceId, authentication)")
    @AuditAction(action = "UPDATE_COMMAND")
    @CacheEvict(value = {DEVICE_COMMANDS, DEVICE_JOURNALS}, allEntries = true)
    public void update(UUID deviceId, UUID commandId, String argsSchema, RequiredRole requiredRole) {
        Command command = commandRepository.findByDeviceIdAndCommandId(deviceId, commandId).orElseThrow(() -> new CommandNotFoundException(deviceId, commandId));

        command.setArgsSchema(argsSchema);
        command.setRequiredRole(requiredRole);
        commandRepository.save(command);
    }

    @Override
    @PreAuthorize("@deviceAccessChecker.isOwner(#deviceId, authentication)")
    @AuditAction(action = "DELETE_COMMAND")
    @CacheEvict(value = {DEVICE_COMMANDS, DEVICE_JOURNALS}, allEntries = true)
    public void delete(UUID deviceId, UUID commandId) {
        Command command = commandRepository.findByDeviceIdAndCommandId(deviceId, commandId).orElseThrow(() -> new CommandNotFoundException(deviceId, commandId));
        commandRepository.delete(command);
    }
}
