package server.executions.internal;

import com.springbt.smarthome.common.audit.AuditAction;
import com.springbt.smarthome.common.metrics.Monitored;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import server.commands.Command;
import server.commands.CommandNotFoundException;
import server.commands.CommandRepository;
import org.springframework.security.access.AccessDeniedException;
import server.commands.RequiredRole;
import server.devices.AccessRole;
import server.devices.DeviceService;
import server.executions.CommandExecutedEvent;
import server.executions.CommandExecution;
import server.executions.CommandExecutionResponse;
import server.devices.CommandExecutionNotFoundException;
import server.executions.CommandExecutionRepository;
import server.executions.CommandExecutionService;
import server.executions.CommandExecutionStrategy;
import server.executions.ExecutionOutcome;
import server.executions.ExecutionStatus;
import server.users.User;
import server.users.UserService;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static server.cache.CacheNames.*;

@Service
class CommandExecutionServiceImpl implements CommandExecutionService {

    private static final Logger log = LoggerFactory.getLogger(CommandExecutionServiceImpl.class);

    private final CommandRepository commandRepository;
    private final DeviceService deviceService;
    private final UserService userService;
    private final CommandArgsValidator commandArgsValidator;
    private final CommandExecutionRepository commandExecutionRepository;
    private final CommandExecutionStrategyResolver strategyResolver;
    private final ApplicationEventPublisher eventPublisher;

    CommandExecutionServiceImpl(
            CommandRepository commandRepository,
            DeviceService deviceService,
            UserService userService,
            CommandArgsValidator commandArgsValidator,
            CommandExecutionRepository commandExecutionRepository,
            CommandExecutionStrategyResolver strategyResolver,
            ApplicationEventPublisher eventPublisher) {
        this.commandRepository = commandRepository;
        this.deviceService = deviceService;
        this.userService = userService;
        this.commandArgsValidator = commandArgsValidator;
        this.commandExecutionRepository = commandExecutionRepository;
        this.strategyResolver = strategyResolver;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    @Monitored
    @AuditAction(action = "EXECUTE_COMMAND")
    @CacheEvict(value = DEVICE_JOURNALS, allEntries = true)
    public CommandExecutionResponse execute(UUID deviceId, UUID commandId, UUID userId, Map<String, Object> args) {
        Command command = commandRepository.findByDeviceIdAndCommandId(deviceId, commandId)
                .orElseThrow(() -> new CommandNotFoundException(deviceId, commandId));
        log.debug("Виконання команди {} на пристрої {} користувачем {}", command.getName(), deviceId, userId);
        requireMayExecute(deviceId, userId, command);
        User executedBy = userService.getUser(userId);
        commandArgsValidator.validate(command.getArgsSchema(), args);

        CommandExecutionStrategy strategy = strategyResolver.resolve(command.getName());

        CommandExecution execution = new CommandExecution(
                command, command.getDevice(), executedBy, args, Instant.now());
        execution = commandExecutionRepository.save(execution.transitionTo(ExecutionStatus.RUNNING));

        ExecutionOutcome outcome = strategy.execute(deviceId, command, args);
        execution = commandExecutionRepository.save(
                execution.transitionTo(outcome.isSuccess() ? ExecutionStatus.SUCCESS : ExecutionStatus.FAILED));

        eventPublisher.publishEvent(new CommandExecutedEvent(execution.getId(), execution.getStatus()));

        return CommandExecutionResponse.from(execution);
    }

    @Override
    @Transactional(readOnly = true)
    @Monitored
    @Cacheable(value = DEVICE_JOURNALS, key = "#deviceId + ':' + (#userId == null ? 'ALL' : #userId)")
    public List<CommandExecutionResponse> findJournal(UUID deviceId, UUID userId) {
        deviceService.findById(deviceId);
        List<CommandExecution> journal = userId == null
                ? commandExecutionRepository.findJournalByDeviceId(deviceId)
                : commandExecutionRepository.findByDeviceIdAndExecutedByIdOrderByRequestedAtDesc(deviceId, userId);
        return journal.stream().map(CommandExecutionResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CommandExecutionResponse findById(UUID deviceId, UUID executionId) {
        return CommandExecutionResponse.from(getExecution(deviceId, executionId));
    }

    @Override
    @Transactional
    @AuditAction(action = "CHANGE_EXECUTION_STATUS")
    @CacheEvict(value = DEVICE_JOURNALS, allEntries = true)
    public CommandExecutionResponse changeStatus(UUID deviceId, UUID executionId, ExecutionStatus status) {
        return CommandExecutionResponse.from(getExecution(deviceId, executionId).transitionTo(status));
    }

    @Override
    @Transactional
    @AuditAction(action = "DELETE_EXECUTION")
    @CacheEvict(value = DEVICE_JOURNALS, allEntries = true)
    public void delete(UUID deviceId, UUID executionId) {
        commandExecutionRepository.delete(getExecution(deviceId, executionId));
    }

    private void requireMayExecute(UUID deviceId, UUID userId, Command command) {
        AccessRole role = deviceService.findRole(deviceId, userId)
                .orElseThrow(() -> new AccessDeniedException("Немає доступу до пристрою " + deviceId));
        if (command.getRequiredRole() == RequiredRole.OWNER && role != AccessRole.OWNER) {
            throw new AccessDeniedException("Команда " + command.getName() + " доступна лише власнику пристрою");
        }
    }

    private CommandExecution getExecution(UUID deviceId, UUID executionId) {
        return commandExecutionRepository.findByIdAndDeviceId(executionId, deviceId)
                .orElseThrow(() -> new CommandExecutionNotFoundException(executionId));
    }
}
