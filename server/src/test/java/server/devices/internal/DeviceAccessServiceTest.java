package server.devices.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import server.devices.AccessAlreadyGrantedException;
import server.devices.AccessGrantedEvent;
import server.devices.AccessRole;
import server.devices.DeviceAccessNotFoundException;
import server.devices.LastOwnerRevocationException;
import server.devices.Device;
import server.devices.DeviceAccessRepository;
import server.devices.DeviceAccessResponse;
import server.devices.DeviceRepository;
import server.devices.DeviceType;
import server.users.User;
import server.users.UserService;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DeviceAccessServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    @Mock
    DeviceRepository deviceRepository;
    @Mock
    DeviceAccessRepository accessRepository;
    @Mock
    UserService userService;
    @Mock
    ApplicationEventPublisher eventPublisher;

    private DeviceAccessService service() {
        return new DeviceAccessService(deviceRepository, accessRepository, userService, eventPublisher);
    }

    @Test
    void grantReturnsDtoAndPublishesAccessGrantedEvent() {
        UUID deviceId = UUID.randomUUID();
        Device device = device(deviceId, "Лампа");
        User owner = user("owner@example.com");
        User guest = user("guest@example.com");
        when(deviceRepository.findByIdWithAccesses(deviceId)).thenReturn(Optional.of(device));
        when(userService.getUserByEmail("guest@example.com")).thenReturn(guest);
        when(accessRepository.existsByDeviceIdAndUserId(deviceId, guest.getId())).thenReturn(false);
        when(userService.getUser(owner.getId())).thenReturn(owner);
        when(deviceRepository.save(device)).thenReturn(device);

        DeviceAccessResponse result = service().grant(deviceId, "guest@example.com", AccessRole.GUEST, owner.getId());

        assertEquals(deviceId, result.deviceId());
        assertEquals(guest.getId(), result.userId());
        assertEquals(AccessRole.GUEST, result.role());
        assertEquals(owner.getId(), result.grantedBy());
        verify(eventPublisher).publishEvent(new AccessGrantedEvent(
                deviceId, "Лампа", "guest@example.com", AccessRole.GUEST, "owner@example.com"));
    }

    @Test
    void grantDoesNotPublishEventWhenAccessAlreadyGranted() {
        UUID deviceId = UUID.randomUUID();
        User guest = user("guest@example.com");
        when(deviceRepository.findByIdWithAccesses(deviceId)).thenReturn(Optional.of(device(deviceId, "Лампа")));
        when(userService.getUserByEmail("guest@example.com")).thenReturn(guest);
        when(accessRepository.existsByDeviceIdAndUserId(deviceId, guest.getId())).thenReturn(true);

        DeviceAccessService subject = service();
        UUID grantedById = UUID.randomUUID();
        assertThrows(AccessAlreadyGrantedException.class,
                () -> subject.grant(deviceId, "guest@example.com", AccessRole.GUEST, grantedById));

        verify(eventPublisher, never()).publishEvent(any(Object.class));
        verify(deviceRepository, never()).save(any());
    }

    @Test
    void revokeRejectsTheLastOwner() {
        UUID deviceId = UUID.randomUUID();
        Device device = device(deviceId, "Лампа");
        User owner = user("owner@example.com");
        device.grantAccess(owner, AccessRole.OWNER, owner, NOW);
        when(deviceRepository.findByIdWithAccesses(deviceId)).thenReturn(Optional.of(device));

        DeviceAccessService subject = service();
        UUID ownerId = owner.getId();
        assertThrows(LastOwnerRevocationException.class, () -> subject.revoke(deviceId, ownerId));

        assertEquals(1, device.getAccesses().size());
        verify(deviceRepository, never()).save(any());
    }

    @Test
    void revokeAllowsOwnerWhenAnotherOwnerRemains() {
        UUID deviceId = UUID.randomUUID();
        Device device = device(deviceId, "Лампа");
        User first = user("first@example.com");
        User second = user("second@example.com");
        device.grantAccess(first, AccessRole.OWNER, first, NOW);
        device.grantAccess(second, AccessRole.OWNER, first, NOW);
        when(deviceRepository.findByIdWithAccesses(deviceId)).thenReturn(Optional.of(device));

        service().revoke(deviceId, first.getId());

        assertEquals(1, device.getAccesses().size());
        verify(deviceRepository).save(device);
    }

    @Test
    void revokeAllowsGuestEvenWhenSingleOwner() {
        UUID deviceId = UUID.randomUUID();
        Device device = device(deviceId, "Лампа");
        User owner = user("owner@example.com");
        User guest = user("guest@example.com");
        device.grantAccess(owner, AccessRole.OWNER, owner, NOW);
        device.grantAccess(guest, AccessRole.GUEST, owner, NOW);
        when(deviceRepository.findByIdWithAccesses(deviceId)).thenReturn(Optional.of(device));

        service().revoke(deviceId, guest.getId());

        assertEquals(1, device.getAccesses().size());
        verify(deviceRepository).save(device);
    }

    @Test
    void revokeThrowsWhenUserHasNoAccess() {
        UUID deviceId = UUID.randomUUID();
        when(deviceRepository.findByIdWithAccesses(deviceId)).thenReturn(Optional.of(device(deviceId, "Лампа")));

        DeviceAccessService subject = service();
        UUID userId = UUID.randomUUID();
        assertThrows(DeviceAccessNotFoundException.class, () -> subject.revoke(deviceId, userId));

        verify(deviceRepository, never()).save(any());
    }

    private static Device device(UUID id, String name) {
        Device device = new Device(name, DeviceType.LAMP, NOW);
        ReflectionTestUtils.setField(device, "id", id);
        return device;
    }

    private static User user(String email) {
        User user = new User(email, "hash", "User", NOW);
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }
}
