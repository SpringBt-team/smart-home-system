package server.notifications.internal;

import com.springbt.smarthome.starter.NotificationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import server.devices.AccessGrantedEvent;
import server.devices.AccessRole;

import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccessNotifierTest {

    private static final AccessGrantedEvent EVENT = new AccessGrantedEvent(
            UUID.randomUUID(), "Лампа", "guest@example.com", AccessRole.GUEST, "owner@example.com");

    @Mock
    private NotificationService notificationService;

    @Test
    void sendsNotificationToGrantee() {
        AccessNotifier notifier = new AccessNotifier(providerOf(notificationService));

        notifier.onAccessGranted(EVENT);

        verify(notificationService).send("guest@example.com",
                "Вам надано доступ GUEST до пристрою «Лампа» (надав owner@example.com)");
    }

    @Test
    void doesNothingWhenNotificationsAreDisabled() {
        AccessNotifier notifier = new AccessNotifier(providerOf(null));

        notifier.onAccessGranted(EVENT);

        verifyNoInteractions(notificationService);
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<NotificationService> providerOf(NotificationService service) {
        ObjectProvider<NotificationService> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(service);
        return provider;
    }
}
