package server.devices.internal;

import org.springframework.stereotype.Service;
import server.devices.AccessRole;
import server.devices.DeviceAccessManager;
import server.devices.DeviceAccessResponse;

import java.util.UUID;

@Service
class DeviceAccessManagerImpl implements DeviceAccessManager {

    private final DeviceAccessService accessService;

    DeviceAccessManagerImpl(DeviceAccessService accessService) {
        this.accessService = accessService;
    }

    @Override
    public DeviceAccessResponse grant(UUID deviceId, String email, AccessRole role, UUID grantedById) {
        return accessService.grant(deviceId, email, role, grantedById);
    }

    @Override
    public void revoke(UUID deviceId, UUID userId) {
        accessService.revoke(deviceId, userId);
    }
}
