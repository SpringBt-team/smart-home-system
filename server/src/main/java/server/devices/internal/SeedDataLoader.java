package server.devices.internal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import server.devices.AccessRole;
import server.devices.Device;
import server.devices.DeviceNotFoundException;
import server.devices.DeviceRepository;
import server.devices.DeviceResponse;
import server.devices.DeviceService;
import server.devices.DeviceType;
import server.users.UserAccount;
import server.users.UserService;
import java.time.Instant;

@Component
@Profile("dev")
class SeedDataLoader implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SeedDataLoader.class);
    private static final String OWNER_EMAIL = "owner@example.com";
    private final UserService userService;
    private final DeviceService deviceService;
    private final DeviceRepository deviceRepository;
    private final String seedPassword;

    SeedDataLoader(UserService userService,
                   DeviceService deviceService,
                   DeviceRepository deviceRepository,
                   @Value("${smarthome.seed.password}") String seedPassword) {
        this.userService = userService;
        this.deviceService = deviceService;
        this.deviceRepository = deviceRepository;
        this.seedPassword = seedPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (alreadySeeded()) {
            log.info("Початкові дані вже існують, пропускаємо");
            return;
        }
        UserAccount owner = userService.register(OWNER_EMAIL, seedPassword, "Owner");
        UserAccount guest = userService.register("guest@example.com", seedPassword, "Guest");
        UserAccount stranger = userService.register("stranger@example.com", seedPassword, "Stranger");
        DeviceResponse lamp = deviceService.create("Seed Lamp", DeviceType.LAMP, owner.id());
        Device device = deviceRepository.findByIdWithAccesses(lamp.id())
                .orElseThrow(() -> new DeviceNotFoundException(lamp.id()));
        device.grantAccess(userService.getUser(guest.id()), AccessRole.GUEST,
                userService.getUser(owner.id()), Instant.now());
        deviceRepository.save(device);
        log.debug("Тестовий користувач: {}", owner.email());
        log.debug("Тестовий користувач: {}", guest.email());
        log.debug("Тестовий користувач: {}", stranger.email());
        log.debug("Ідентифікатор тестового пристрою: {}", lamp.id());
    }

    private boolean alreadySeeded() {
        return userService.findAll(OWNER_EMAIL).stream()
                .anyMatch(user -> OWNER_EMAIL.equalsIgnoreCase(user.email()));
    }
}