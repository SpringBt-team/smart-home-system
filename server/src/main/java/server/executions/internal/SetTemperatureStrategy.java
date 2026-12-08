package server.executions.internal;

import org.springframework.stereotype.Component;
import server.executions.DeviceClient;

@Component
class SetTemperatureStrategy extends AbstractDeviceCommandStrategy {

    SetTemperatureStrategy(DeviceClient deviceClient) {
        super("set_temperature", deviceClient, args -> requireNumber(args, "temperature"));
    }
}
