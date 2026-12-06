package com.springbt.smarthome.starter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationAutoConfigurationTest {
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(NotificationAutoConfiguration.class));
    @Test
    void createsServiceWhenEnabled() {
        runner.withPropertyValues("smarthome.notifications.enabled=true")
                .run(context -> assertThat(context).hasSingleBean(NotificationService.class));
    }
    @Test
    void createsNoServiceWhenDisabled() {
        runner.withPropertyValues("smarthome.notifications.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(NotificationService.class));
    }
    @Test
    void createsServiceByDefault() {
        runner.run(context -> assertThat(context).hasSingleBean(NotificationService.class));
    }
    @Test
    void backsOffWhenApplicationDefinesOwnService() {
        runner.withUserConfiguration(CustomConfig.class)
                .run(context -> {
                    assertThat(context).hasSingleBean(NotificationService.class);
                    assertThat(context.getBean(NotificationService.class))
                            .isInstanceOf(CustomNotificationService.class);
                });
    }
    @Test
    void usesDefaultSender() {
        runner.run(context -> assertThat(context.getBean(NotificationProperties.class).sender())
                .isEqualTo("smart-home"));
    }
    @Test
    void bindsConfiguredSender() {
        runner.withPropertyValues("smarthome.notifications.sender=my-home")
                .run(context -> assertThat(context.getBean(NotificationProperties.class).sender())
                        .isEqualTo("my-home"));
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomConfig {
        @Bean
        NotificationService customNotificationService() {
            return new CustomNotificationService();
        }
    }
    static class CustomNotificationService implements NotificationService {
        private final List<String> sent = new ArrayList<>();

        @Override
        public void send(String recipient, String message) {
            sent.add(recipient + ": " + message);
        }
    }
}