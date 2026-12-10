package server.openapi;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.tags.Tag;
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
                .tags(List.of(
                        new Tag().name(ApiTags.AUDIT).description(
                                "Операції, що пишуть запис у таблицю audit_log: хто, що, з якими параметрами й з яким "
                                        + "результатом. Реалізовано аспектом AuditLoggingAspect (@AuditAction), "
                                        + "запис іде в окремій транзакції REQUIRES_NEW, тож зберігається навіть при відкаті."),
                        new Tag().name(ApiTags.MONITORING).description(
                                "Операції, час виконання яких вимірює аспект PerformanceMonitoringAspect (@Monitored, "
                                        + "метрика smarthome.operation.duration); виконання команд додатково рахує "
                                        + "лічильник smarthome.commands.executed. Метрики доступні в /actuator/metrics."),
                        new Tag().name(ApiTags.CACHING).description(
                                "Читання повертаються з кешу (@Cacheable), а зміни скидають відповідні записи "
                                        + "(@CacheEvict): списки й картки пристроїв, команди, журнал виконань."),
                        new Tag().name(ApiTags.EVENTS).description(
                                "Операції, що публікують подію Spring Modulith (CommandExecutedEvent, AccessGrantedEvent): "
                                        + "слухачі виконуються після коміту транзакції, без впливу на відповідь."),
                        new Tag().name(ApiTags.OWNER_ONLY).description(
                                "Доступні лише власнику пристрою: перевірка @PreAuthorize через DeviceAccessChecker; "
                                        + "для інших користувачів відповідь 403.")))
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
