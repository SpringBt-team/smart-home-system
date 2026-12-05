package server.support;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

@Configuration(proxyBeanMethods = false)
public class StubChatModelConfiguration {

    @Bean
    @Primary
    public StubChatModel stubChatModel() {
        return new StubChatModel();
    }
}
