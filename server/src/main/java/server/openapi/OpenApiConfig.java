package server.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
class OpenApiConfig {

    @Bean
    OpenAPI smartHomeOpenApi(@Value("${smarthome.openapi.server-url}") String serverUrl) {
        return new OpenAPI()
                .info(new Info()
                        .title("API розумного дому")
                        .version("0.1.0")
                        .description("REST API системи керування розумним домом: користувачі, пристрої, "
                                + "команди пристроїв, права доступу та журнал виконання команд."))
                .servers(List.of(new Server()
                        .url(serverUrl)
                        .description("Локальне середовище")));
    }
}
