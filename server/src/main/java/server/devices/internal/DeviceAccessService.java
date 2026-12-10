package server.devices.internal;
import com.springbt.smarthome.common.audit.AuditAction;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Caching;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import server.devices.AccessAlreadyGrantedException;
import server.devices.AccessGrantedEvent;
import server.devices.AccessRole;
import server.devices.Device;
import server.devices.DeviceAccess;
import server.devices.DeviceAccessNotFoundException;
import server.devices.DeviceAccessRepository;
import server.devices.DeviceAccessResponse;
import server.devices.LastOwnerRevocationException;
import server.devices.DeviceNotFoundException;
import server.devices.DeviceRepository;
import server.users.User;
import server.users.UserService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;

import static server.cache.CacheNames.*;

@Service
@Transactional
public class DeviceAccessService {

    private final DeviceRepository deviceRepository;
    private final DeviceAccessRepository accessRepository;
    private final UserService userService;
    private final ApplicationEventPublisher eventPublisher;

    DeviceAccessService(
            DeviceRepository deviceRepository,
            DeviceAccessRepository accessRepository,
            UserService userService,
            ApplicationEventPublisher eventPublisher) {
        this.deviceRepository = deviceRepository;
        this.accessRepository = accessRepository;
        this.userService = userService;
        this.eventPublisher = eventPublisher;
    }

    @PreAuthorize("@deviceAccessChecker.isOwner(#deviceId, authentication)")
    @AuditAction(action = "GRANT_ACCESS")
    @Caching(evict = {
            @CacheEvict(value = DEVICE_DETAILS, key = "#deviceId"),
            @CacheEvict(value = {DEVICE_LIST, USER_DEVICES}, allEntries = true)
    })
    public DeviceAccessResponse grant(
            UUID deviceId,
            String email,
            AccessRole role,
            UUID grantedById) {

        Device device = deviceRepository.findByIdWithAccesses(deviceId)
                .orElseThrow(() -> new DeviceNotFoundException(deviceId));
        User targetUser = userService.getUserByEmail(email);
        if (accessRepository.existsByDeviceIdAndUserId(
                deviceId, targetUser.getId())) {
            throw new AccessAlreadyGrantedException();
        }
        User grantedBy = userService.getUser(grantedById);
        device.grantAccess(
                targetUser,
                role,
                grantedBy,
                Instant.now()
        );
        Device saved = deviceRepository.save(device);
        DeviceAccess granted = saved.getAccesses().stream()
                .filter(access ->
                        access.getUserId().equals(targetUser.getId()))
                .findFirst()
                .orElseThrow();
        eventPublisher.publishEvent(new AccessGrantedEvent(
                saved.getId(), saved.getName(), targetUser.getEmail(), role, grantedBy.getEmail()));
        return DeviceAccessResponse.from(granted);
    }

    @PreAuthorize("@deviceAccessChecker.isOwner(#deviceId, authentication)")
    @AuditAction(action = "REVOKE_ACCESS")
    @Caching(evict = {
            @CacheEvict(value = DEVICE_DETAILS, key = "#deviceId"),
            @CacheEvict(value = {DEVICE_LIST, USER_DEVICES}, allEntries = true)
    })
    public void revoke(UUID deviceId, UUID userId) {
        Device device = deviceRepository.findByIdWithAccesses(deviceId)
                .orElseThrow(() -> new DeviceNotFoundException(deviceId));
        DeviceAccess target = device.getAccesses().stream()
                .filter(access -> access.getUserId().equals(userId))
                .findFirst()
                .orElseThrow(DeviceAccessNotFoundException::new);
        long owners = device.getAccesses().stream()
                .filter(access -> access.getRole() == AccessRole.OWNER)
                .count();
        if (target.getRole() == AccessRole.OWNER && owners == 1) {
            throw new LastOwnerRevocationException();
        }
        device.revokeAccess(userId);
        deviceRepository.save(device);
    }

    @Transactional(readOnly = true)
    List<DeviceAccessResponse> findByDevice(UUID deviceId) {
        Device device = deviceRepository.findByIdWithAccesses(deviceId)
                .orElseThrow(() -> new DeviceNotFoundException(deviceId));
        return device.getAccesses().stream().map(DeviceAccessResponse::from).toList();
    }

    @Transactional(readOnly = true)
    List<DeviceAccessResponse> findByUser(UUID userId) {
        return accessRepository.findAllByUserIdWithDevice(userId).stream()
                .map(DeviceAccessResponse::from)
                .toList();
    }
}