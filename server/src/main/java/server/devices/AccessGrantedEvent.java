package server.devices;

import java.util.UUID;

public record AccessGrantedEvent(
        UUID deviceId,
        String deviceName,
        String granteeEmail,
        AccessRole role,
        String grantedByEmail) {
}
