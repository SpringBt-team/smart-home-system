package server.executions.internal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.ReflectionTestUtils;
import server.cache.CacheConfiguration;
import server.commands.Command;
import server.commands.CommandRepository;
import server.commands.RequiredRole;
import server.devices.Device;
import server.devices.DeviceService;
import server.devices.DeviceType;
import server.executions.CommandExecution;
import server.executions.CommandExecutionRepository;
import server.executions.CommandExecutionService;
import server.executions.ExecutionStatus;
import server.users.UserService;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(classes = {CacheConfiguration.class, CommandExecutionServiceImpl.class})
class JournalCachingTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @MockitoBean
    private CommandRepository commandRepository;

    @MockitoBean
    private DeviceService deviceService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private CommandArgsValidator commandArgsValidator;

    @MockitoBean
    private CommandExecutionRepository commandExecutionRepository;

    @MockitoBean
    private CommandExecutionStrategyResolver strategyResolver;

    @Autowired
    private CommandExecutionService executionService;

    @Autowired
    private CacheManager cacheManager;

    private Device device;
    private UUID executionId;

    @BeforeEach
    void setUp() {
        cacheManager.getCacheNames().forEach(name -> {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        });
        device = new Device("Лампа", DeviceType.LAMP, NOW);
        ReflectionTestUtils.setField(device, "id", UUID.randomUUID());
        Command command = new Command(device, "turn_on", "{}", RequiredRole.GUEST, NOW);
        ReflectionTestUtils.setField(command, "id", UUID.randomUUID());
        CommandExecution execution = new CommandExecution(command, device, null, Map.of(), NOW);
        executionId = UUID.randomUUID();
        ReflectionTestUtils.setField(execution, "id", executionId);
        when(commandExecutionRepository.findJournalByDeviceId(device.getId())).thenReturn(List.of(execution));
        when(commandExecutionRepository.findByDeviceIdAndExecutedByIdOrderByRequestedAtDesc(device.getId(), USER_ID))
                .thenReturn(List.of());
        when(commandExecutionRepository.findByIdAndDeviceId(executionId, device.getId()))
                .thenReturn(Optional.of(execution));
    }

    @Test
    void journalIsCachedSeparatelyForAllAndPerUser() {
        executionService.findJournal(device.getId(), null);
        executionService.findJournal(device.getId(), null);
        executionService.findJournal(device.getId(), USER_ID);
        executionService.findJournal(device.getId(), USER_ID);

        verify(commandExecutionRepository, times(1)).findJournalByDeviceId(device.getId());
        verify(commandExecutionRepository, times(1))
                .findByDeviceIdAndExecutedByIdOrderByRequestedAtDesc(device.getId(), USER_ID);
    }

    @Test
    void changeStatusEvictsJournal() {
        executionService.findJournal(device.getId(), null);
        clearInvocations(commandExecutionRepository);

        executionService.changeStatus(device.getId(), executionId, ExecutionStatus.RUNNING);
        executionService.findJournal(device.getId(), null);

        verify(commandExecutionRepository, times(1)).findJournalByDeviceId(device.getId());
    }

    @Test
    void deleteEvictsJournal() {
        executionService.findJournal(device.getId(), null);
        clearInvocations(commandExecutionRepository);

        executionService.delete(device.getId(), executionId);
        executionService.findJournal(device.getId(), null);

        verify(commandExecutionRepository, times(1)).findJournalByDeviceId(device.getId());
    }
}
