package server.metrics;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import server.devices.DeviceRepository;

@Component
class DeviceCountGauge {

    static final String METRIC_NAME = "smarthome.devices.count";

    DeviceCountGauge(MeterRegistry meterRegistry, DeviceRepository deviceRepository) {
        Gauge.builder(METRIC_NAME, deviceRepository, DeviceRepository::count)
                .description("Поточна кількість пристроїв у системі")
                .register(meterRegistry);
    }
}
