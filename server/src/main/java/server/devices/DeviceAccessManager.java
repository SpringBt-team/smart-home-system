package server.devices;

import java.util.UUID;

public interface DeviceAccessManager {

    DeviceAccessResponse grant(UUID deviceId, String email, AccessRole role, UUID grantedById);

    void revoke(UUID deviceId, UUID userId);
}
