package server.notifications.internal;

import com.springbt.smarthome.starter.NotificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;
import server.devices.AccessGrantedEvent;

@Component
class AccessNotifier {

    private static final Logger log = LoggerFactory.getLogger(AccessNotifier.class);

    private final ObjectProvider<NotificationService> notificationService;

    AccessNotifier(ObjectProvider<NotificationService> notificationService) {
        this.notificationService = notificationService;
    }

    @ApplicationModuleListener
    void onAccessGranted(AccessGrantedEvent event) {
        NotificationService service = notificationService.getIfAvailable();
        if (service == null) {
            log.debug("Сповіщення вимкнені, пропускаємо сповіщення про доступ для {}", event.granteeEmail());
            return;
        }
        service.send(event.granteeEmail(), message(event));
    }

    static String message(AccessGrantedEvent event) {
        return "Вам надано доступ " + event.role() + " до пристрою «" + event.deviceName()
                + "» (надав " + event.grantedByEmail() + ")";
    }
}
