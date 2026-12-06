package server.devices;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeviceService {

    DeviceResponse create(String name, DeviceType type, UUID ownerId);
    DeviceSummary findById(UUID id);
    List<DeviceResponse> findAll(DeviceType type);
    DeviceResponse getWithAccesses(UUID id);
    DeviceResponse rename(UUID id, String name);
    void delete(UUID id);
    List<UserDevice> findAllForUser(UUID userId);
    Optional<AccessRole> findRole(UUID deviceId, UUID userId);
}
