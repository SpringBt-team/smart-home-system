package server.executions.internal;

import org.springframework.stereotype.Component;
import server.executions.DeviceClient;

import java.util.Set;

@Component
class SetModeStrategy extends AbstractDeviceCommandStrategy {

    private static final Set<String> MODES = Set.of("auto", "cool", "heat", "dry", "fan");

    SetModeStrategy(DeviceClient deviceClient) {
        super("set_mode", deviceClient, args -> requireOneOf(args, "mode", MODES));
    }
}
