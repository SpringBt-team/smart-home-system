package server.devices.internal;

import com.springbt.smarthome.common.audit.AuditAction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import server.devices.AccessRole;
import server.devices.Device;
import server.devices.UserDevice;
import server.devices.DeviceAccessRepository;
import server.devices.DeviceNotFoundException;
import server.devices.DeviceRepository;
import server.devices.DeviceResponse;
import server.devices.DeviceService;
import server.devices.DeviceSummary;
import server.devices.DeviceType;
import server.users.User;
import server.users.UserService;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
class DeviceServiceImpl implements DeviceService {

    private final DeviceRepository deviceRepository;
    private final UserService userService;
    private final Clock clock;
    private final DeviceAccessRepository deviceAccessRepository;

    DeviceServiceImpl(DeviceRepository deviceRepository,
                      DeviceAccessRepository deviceAccessRepository,
                      UserService userService, Clock clock) {
        this.deviceRepository = deviceRepository;
        this.deviceAccessRepository = deviceAccessRepository;
        this.userService = userService;
        this.clock = clock;
    }

    @Override
    @Transactional
    @AuditAction(action = "CREATE_DEVICE")
    public DeviceResponse create(String name, DeviceType type, UUID ownerId) {
        Instant now = Instant.now(clock);
        Device device = new Device(name, type, now);
        if (ownerId != null) {
            User owner = userService.getUser(ownerId);
            device.grantAccess(owner, AccessRole.OWNER, owner, now);
        }
        return DeviceResponse.from(deviceRepository.save(device));
    }

    @Override
    @Transactional(readOnly = true)
    public DeviceSummary findById(UUID id) {
        return DeviceSummary.from(getDevice(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeviceResponse> findAll(DeviceType type) {
        List<Device> devices = type == null
                ? deviceRepository.findAllWithAccesses()
                : deviceRepository.findByTypeOrderByNameAsc(type);
        return devices.stream().map(DeviceResponse::from).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public DeviceResponse getWithAccesses(UUID id) {
        return DeviceResponse.from(getDeviceWithAccesses(id));
    }

    @Override
    @Transactional
    @AuditAction(action = "RENAME_DEVICE")
    public DeviceResponse rename(UUID id, String name) {
        Device device = getDeviceWithAccesses(id);
        device.rename(name);
        return DeviceResponse.from(device);
    }

    @Override
    @Transactional
    @AuditAction(action = "DELETE_DEVICE")
    public void delete(UUID id) {
        deviceRepository.delete(getDevice(id));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserDevice> findAllForUser(UUID userId) {
        return deviceAccessRepository.findAllByUserIdWithDevice(userId).stream()
                .map(access -> new UserDevice(DeviceSummary.from(access.getDevice()), access.getRole()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccessRole> findRole(UUID deviceId, UUID userId) {
        return deviceAccessRepository.findAllByUserIdWithDevice(userId).stream()
                .filter(access -> access.getDevice().getId().equals(deviceId))
                .map(access -> access.getRole())
                .findFirst();
    }

    private Device getDevice(UUID id) {
        return deviceRepository.findById(id).orElseThrow(() -> new DeviceNotFoundException(id));
    }

    private Device getDeviceWithAccesses(UUID id) {
        return deviceRepository.findByIdWithAccesses(id).orElseThrow(() -> new DeviceNotFoundException(id));
    }
}
