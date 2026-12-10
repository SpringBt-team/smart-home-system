package server.commands.internal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.test.util.ReflectionTestUtils;
import server.cache.CacheConfiguration;
import server.commands.Command;
import server.commands.CommandRepository;
import server.commands.CommandService;
import server.commands.RequiredRole;
import server.devices.Device;
import server.devices.DeviceRepository;
import server.devices.DeviceType;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringJUnitConfig(classes = {
        CacheConfiguration.class, CommandServiceImpl.class, CommandCachingTest.ClockConfiguration.class})
class CommandCachingTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Configuration(proxyBeanMethods = false)
    static class ClockConfiguration {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @MockitoBean
    private CommandRepository commandRepository;

    @MockitoBean
    private DeviceRepository deviceRepository;

    @Autowired
    private CommandService commandService;

    @Autowired
    private CacheManager cacheManager;

    private Device device;
    private Command command;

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
        command = new Command(device, "turn_on", "{}", RequiredRole.GUEST, NOW);
        ReflectionTestUtils.setField(command, "id", UUID.randomUUID());
        when(deviceRepository.existsById(device.getId())).thenReturn(true);
        when(commandRepository.findByDeviceIdOrderByNameAsc(device.getId())).thenReturn(List.of(command));
        when(commandRepository.findByDeviceIdAndRequiredRoleOrderByNameAsc(device.getId(), RequiredRole.GUEST))
                .thenReturn(List.of(command));
    }

    @Test
    void commandListIsCachedSeparatelyForEachRoleFilter() {
        commandService.findAllByDevice(device.getId(), null);
        commandService.findAllByDevice(device.getId(), null);
        commandService.findAllByDevice(device.getId(), RequiredRole.GUEST);
        commandService.findAllByDevice(device.getId(), RequiredRole.GUEST);

        verify(commandRepository, times(1)).findByDeviceIdOrderByNameAsc(device.getId());
        verify(commandRepository, times(1))
                .findByDeviceIdAndRequiredRoleOrderByNameAsc(device.getId(), RequiredRole.GUEST);
    }

    @Test
    void createEvictsCommandList() {
        when(deviceRepository.findById(device.getId())).thenReturn(Optional.of(device));
        when(commandRepository.existsByDeviceIdAndName(device.getId(), "turn_off")).thenReturn(false);
        when(commandRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
        commandService.findAllByDevice(device.getId(), null);
        clearInvocations(commandRepository);

        commandService.create(device.getId(), "turn_off", "{}", RequiredRole.GUEST);
        commandService.findAllByDevice(device.getId(), null);

        verify(commandRepository, times(1)).findByDeviceIdOrderByNameAsc(device.getId());
    }

    @Test
    void updateEvictsCommandList() {
        when(commandRepository.findByDeviceIdAndCommandId(device.getId(), command.getId()))
                .thenReturn(Optional.of(command));
        commandService.findAllByDevice(device.getId(), null);
        clearInvocations(commandRepository);

        commandService.update(device.getId(), command.getId(), "{}", RequiredRole.OWNER);
        commandService.findAllByDevice(device.getId(), null);

        verify(commandRepository, times(1)).findByDeviceIdOrderByNameAsc(device.getId());
    }

    @Test
    void deleteEvictsCommandList() {
        when(commandRepository.findByDeviceIdAndCommandId(device.getId(), command.getId()))
                .thenReturn(Optional.of(command));
        commandService.findAllByDevice(device.getId(), null);
        clearInvocations(commandRepository);

        commandService.delete(device.getId(), command.getId());
        commandService.findAllByDevice(device.getId(), null);

        verify(commandRepository, times(1)).findByDeviceIdOrderByNameAsc(device.getId());
    }
}
