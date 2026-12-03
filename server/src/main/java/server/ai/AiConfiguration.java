package server.ai;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AiConfiguration {

    @Bean
    ChatClient imageAnalysisChatClient(ChatClient.Builder builder) {
        return builder
                .defaultSystem("""
                        Ви є асистентом системи керування розумним домом.
                        Користувач надсилає фото побутового пристрою, який хоче додати в систему. Визначте:
                        1. deviceType — одне зі значень: LAMP, KETTLE, AC, COFFEE_MACHINE, BLINDS.
                           Якщо на фото немає жодного з цих пристроїв, поверніть UNKNOWN.
                        2. suggestedName — коротка назва пристрою українською (наприклад «Настільна лампа»).
                        3. summary — одне-два речення українською про те, що видно на фото.
                        Не вигадуйте того, чого не видно на фото. Якщо сумніваєтесь, використовуйте UNKNOWN.
                        """)
                .build();
    }
}
