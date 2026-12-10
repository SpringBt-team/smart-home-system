package server.executions.internal;

import server.commands.Command;
import server.executions.CommandExecutionStrategy;
import server.executions.DeviceClient;
import server.executions.ExecutionOutcome;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

abstract class AbstractDeviceCommandStrategy implements CommandExecutionStrategy {

    private static final String ARGUMENT_PREFIX = "Аргумент ";

    private final String commandName;
    private final DeviceClient deviceClient;
    private final Function<Map<String, Object>, Optional<ExecutionOutcome>> validator;

    AbstractDeviceCommandStrategy(String commandName, DeviceClient deviceClient) {
        this(commandName, deviceClient, args -> Optional.empty());
    }

    AbstractDeviceCommandStrategy(String commandName, DeviceClient deviceClient,
                                  Function<Map<String, Object>, Optional<ExecutionOutcome>> validator) {
        this.commandName = commandName;
        this.deviceClient = deviceClient;
        this.validator = validator;
    }

    @Override
    public boolean supports(String commandName) {
        return this.commandName.equals(commandName);
    }

    @Override
    public ExecutionOutcome execute(UUID deviceId, Command command, Map<String, Object> args) {
        Map<String, Object> safeArgs = args == null ? Map.of() : args;
        return validator.apply(safeArgs).orElseGet(() -> deviceClient.send(deviceId, commandName, safeArgs));
    }

    private static Optional<ExecutionOutcome> rejected(String message) {
        return Optional.of(ExecutionOutcome.rejected(message));
    }

    static Optional<ExecutionOutcome> requireNumber(Map<String, Object> args, String key) {
        if (!(args.get(key) instanceof Number)) {
            return rejected(ARGUMENT_PREFIX + key + " є обов'язковим і має бути числом");
        }
        return Optional.empty();
    }

    static Optional<ExecutionOutcome> requireIntInRange(
            Map<String, Object> args, String key, int min, int max) {
        if (!(args.get(key) instanceof Number number)) {
            return rejected(ARGUMENT_PREFIX + key + " є обов'язковим і має бути числом");
        }
        int value = number.intValue();
        if (value < min || value > max) {
            return rejected(ARGUMENT_PREFIX + key + " має бути в межах " + min + ".." + max);
        }
        return Optional.empty();
    }

    static Optional<ExecutionOutcome> requireOneOf(
            Map<String, Object> args, String key, Set<String> allowed) {
        if (!(args.get(key) instanceof String value) || value.isBlank()) {
            return rejected(ARGUMENT_PREFIX + key + " є обов'язковим і має бути рядком");
        }
        if (!allowed.contains(value)) {
            return rejected(ARGUMENT_PREFIX + key + " має бути одним із " + allowed);
        }
        return Optional.empty();
    }
}
