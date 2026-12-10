package server.devices.internal;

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
import server.devices.AccessRole;
import server.devices.Device;
import server.devices.DeviceAccessRepository;
import server.devices.DeviceRepository;
import server.devices.DeviceService;
import server.devices.DeviceType;
import server.users.User;
import server.users.UserService;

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
        CacheConfiguration.class, DeviceServiceImpl.class, DeviceAccessService.class,
        DeviceCachingTest.ClockConfiguration.class})
class DeviceCachingTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Configuration(proxyBeanMethods = false)
    static class ClockConfiguration {
        @Bean
        Clock clock() {
            return Clock.fixed(NOW, ZoneOffset.UTC);
        }
    }

    @MockitoBean
    private DeviceRepository deviceRepository;

    @MockitoBean
    private DeviceAccessRepository deviceAccessRepository;

    @MockitoBean
    private UserService userService;

    @Autowired
    private DeviceService deviceService;

    @Autowired
    private DeviceAccessService accessService;

    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    void clearCaches() {
        cacheManager.getCacheNames().forEach(name -> {
            Cache cache = cacheManager.getCache(name);
            if (cache != null) {
                cache.clear();
            }
        });
    }

    @Test
    void findByIdReadsRepositoryOnlyOnce() {
        Device device = device("Лампа");
        when(deviceRepository.findById(device.getId())).thenReturn(Optional.of(device));

        deviceService.findById(device.getId());
        deviceService.findById(device.getId());

        verify(deviceRepository, times(1)).findById(device.getId());
    }

    @Test
    void renameEvictsOnlyTheRenamedDevice() {
        Device lamp = device("Лампа");
        Device kettle = device("Чайник");
        when(deviceRepository.findById(lamp.getId())).thenReturn(Optional.of(lamp));
        when(deviceRepository.findById(kettle.getId())).thenReturn(Optional.of(kettle));
        when(deviceRepository.findByIdWithAccesses(lamp.getId())).thenReturn(Optional.of(lamp));
        deviceService.findById(lamp.getId());
        deviceService.findById(kettle.getId());

        deviceService.rename(lamp.getId(), "Нова лампа");
        clearInvocations(deviceRepository);
        deviceService.findById(lamp.getId());
        deviceService.findById(kettle.getId());

        verify(deviceRepository, times(1)).findById(lamp.getId());
        verify(deviceRepository, times(0)).findById(kettle.getId());
    }

    @Test
    void getWithAccessesIsCachedAndEvictedByGrant() {
        Device device = device("Лампа");
        User owner = user("owner@example.com");
        User guest = user("guest@example.com");
        when(deviceRepository.findByIdWithAccesses(device.getId())).thenReturn(Optional.of(device));
        when(userService.getUserByEmail("guest@example.com")).thenReturn(guest);
        when(userService.getUser(owner.getId())).thenReturn(owner);
        when(deviceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        deviceService.getWithAccesses(device.getId());
        deviceService.getWithAccesses(device.getId());
        verify(deviceRepository, times(1)).findByIdWithAccesses(device.getId());

        accessService.grant(device.getId(), "guest@example.com", AccessRole.GUEST, owner.getId());
        clearInvocations(deviceRepository);
        deviceService.getWithAccesses(device.getId());

        verify(deviceRepository, times(1)).findByIdWithAccesses(device.getId());
    }

    @Test
    void findAllIsCachedSeparatelyForEachTypeFilter() {
        when(deviceRepository.findAllWithAccesses()).thenReturn(List.of(device("Лампа")));
        when(deviceRepository.findByTypeOrderByNameAsc(DeviceType.LAMP)).thenReturn(List.of(device("Лампа")));

        deviceService.findAll(null);
        deviceService.findAll(null);
        deviceService.findAll(DeviceType.LAMP);
        deviceService.findAll(DeviceType.LAMP);

        verify(deviceRepository, times(1)).findAllWithAccesses();
        verify(deviceRepository, times(1)).findByTypeOrderByNameAsc(DeviceType.LAMP);
    }

    @Test
    void findAllForUserIsServedFromCache() {
        UUID userId = UUID.randomUUID();
        when(deviceAccessRepository.findAllByUserIdWithDevice(userId)).thenReturn(List.of());

        deviceService.findAllForUser(userId);
        deviceService.findAllForUser(userId);

        verify(deviceAccessRepository, times(1)).findAllByUserIdWithDevice(userId);
    }

    @Test
    void createEvictsDeviceListAndUserDevices() {
        UUID userId = UUID.randomUUID();
        when(deviceRepository.findAllWithAccesses()).thenReturn(List.of());
        when(deviceAccessRepository.findAllByUserIdWithDevice(userId)).thenReturn(List.of());
        when(deviceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        deviceService.findAll(null);
        deviceService.findAllForUser(userId);
        User creator = user("creator@example.com");
        when(userService.getUser(creator.getId())).thenReturn(creator);
        clearInvocations(deviceRepository, deviceAccessRepository);

        deviceService.create("Нова лампа", DeviceType.LAMP, creator.getId());
        deviceService.findAll(null);
        deviceService.findAllForUser(userId);

        verify(deviceRepository, times(1)).findAllWithAccesses();
        verify(deviceAccessRepository, times(1)).findAllByUserIdWithDevice(userId);
    }

    @Test
    void revokeEvictsDeviceListAndDetails() {
        Device device = device("Лампа");
        User guest = user("guest@example.com");
        device.grantAccess(guest, AccessRole.GUEST, guest, NOW);
        when(deviceRepository.findByIdWithAccesses(device.getId())).thenReturn(Optional.of(device));
        when(deviceRepository.findAllWithAccesses()).thenReturn(List.of(device));
        deviceService.getWithAccesses(device.getId());
        deviceService.findAll(null);

        accessService.revoke(device.getId(), guest.getId());
        clearInvocations(deviceRepository);
        deviceService.getWithAccesses(device.getId());
        deviceService.findAll(null);

        verify(deviceRepository, times(1)).findByIdWithAccesses(device.getId());
        verify(deviceRepository, times(1)).findAllWithAccesses();
    }

    @Test
    void deleteEvictsDeviceFromEveryDeviceCache() {
        Device device = device("Лампа");
        when(deviceRepository.findById(device.getId())).thenReturn(Optional.of(device));
        when(deviceRepository.findAllWithAccesses()).thenReturn(List.of(device));
        deviceService.findById(device.getId());
        deviceService.findAll(null);

        deviceService.delete(device.getId());
        clearInvocations(deviceRepository);
        deviceService.findById(device.getId());
        deviceService.findAll(null);

        verify(deviceRepository, times(1)).findById(device.getId());
        verify(deviceRepository, times(1)).findAllWithAccesses();
    }

    private static Device device(String name) {
        Device device = new Device(name, DeviceType.LAMP, NOW);
        ReflectionTestUtils.setField(device, "id", UUID.randomUUID());
        return device;
    }

    private static User user(String email) {
        User user = new User(email, "hash", "User", NOW);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }
}
