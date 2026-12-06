package server.devices;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Короткий опис пристрою без списку доступів")
public record DeviceSummary(
        @Schema(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        UUID id,

        @Schema(description = "Назва пристрою", example = "Лампа у вітальні")
        String name,

        @Schema(description = "Тип пристрою", example = "LAMP")
        DeviceType type,

        @Schema(description = "Момент створення (UTC)", example = "2026-10-06T12:00:00Z")
        Instant createdAt) {

    public static DeviceSummary from(Device device) {
        return new DeviceSummary(device.getId(), device.getName(), device.getType(), device.getCreatedAt());
    }
}
