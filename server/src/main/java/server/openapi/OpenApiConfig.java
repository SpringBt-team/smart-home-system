package server.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
class OpenApiConfig {

    static final String BEARER_SCHEME = "bearerAuth";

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
                        .description("Локальне середовище")))
                .components(new Components().addSecuritySchemes(BEARER_SCHEME, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Токен із відповіді на POST /login; вставляється без префікса Bearer.")));
    }

    @Bean
    OperationCustomizer bearerRequirementCustomizer() {
        return (operation, handlerMethod) -> {
            if (handlerMethod.hasMethodAnnotation(PublicEndpoint.class)) {
                return operation;
            }
            return operation.addSecurityItem(new SecurityRequirement().addList(BEARER_SCHEME));
        };
    }
}
