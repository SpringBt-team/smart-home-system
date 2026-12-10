package server.executions.internal;

import org.springframework.stereotype.Component;
import server.executions.DeviceClient;

@Component
class SetBrightnessStrategy extends AbstractDeviceCommandStrategy {

    SetBrightnessStrategy(DeviceClient deviceClient) {
        super("set_brightness", deviceClient, args -> requireIntInRange(args, "brightness", 0, 100));
    }
}
