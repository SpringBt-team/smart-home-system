package server.auth.internal;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.stereotype.Component;
import server.ApiPaths;

@Component
class LoginOpenApiCustomizer implements OpenApiCustomizer {

    private static final String JSON = "application/json";
    private static final String PROBLEM_JSON = "application/problem+json";
    private static final String SCHEMAS = "#/components/schemas/";

    @Override
    public void customise(OpenAPI openApi) {
        if (openApi.getComponents() == null) {
            openApi.setComponents(new Components());
        }
        ModelConverters.getInstance().readAll(LoginRequest.class).forEach(openApi.getComponents()::addSchemas);
        ModelConverters.getInstance().readAll(AuthResponse.class).forEach(openApi.getComponents()::addSchemas);
        openApi.path(ApiPaths.LOGIN, new PathItem().post(loginOperation()));
    }

    private Operation loginOperation() {
        return new Operation()
                .addTagsItem("Автентифікація")
                .summary("Увійти в систему")
                .description("Перевіряє email і пароль та видає JWT. Токен вставляється в Authorize без префікса Bearer.")
                .requestBody(new RequestBody()
                        .description("Email і пароль користувача")
                        .required(true)
                        .content(content(JSON, LoginRequest.class.getSimpleName())))
                .responses(new ApiResponses()
                        .addApiResponse("200", new ApiResponse()
                                .description("Вхід виконано, токен видано")
                                .content(content(JSON, AuthResponse.class.getSimpleName())))
                        .addApiResponse("401", new ApiResponse()
                                .description("Невірні облікові дані.")
                                .content(content(PROBLEM_JSON, "ProblemDetail"))));
    }

    private Content content(String mediaType, String schemaName) {
        return new Content().addMediaType(mediaType,
                new MediaType().schema(new Schema<>().$ref(SCHEMAS + schemaName)));
    }
}
