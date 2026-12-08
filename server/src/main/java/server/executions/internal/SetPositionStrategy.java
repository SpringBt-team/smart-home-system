package server.executions.internal;

import org.springframework.stereotype.Component;
import server.executions.DeviceClient;

@Component
class SetPositionStrategy extends AbstractDeviceCommandStrategy {

    SetPositionStrategy(DeviceClient deviceClient) {
        super("set_position", deviceClient, args -> requireIntInRange(args, "position", 0, 100));
    }
}
