package server.openapi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import server.support.IntegrationTest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class OpenApiSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void documentShouldDeclareBearerScheme() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.type").value("http"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"));
    }

    @Test
    void protectedOperationsShouldRequireBearerAndPublicOnesShouldNot() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/users/{id}'].get.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/login'].post.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/users'].post.security").doesNotExist());
    }

    @Test
    void adminUserManagementShouldBeDocumentedFromActuator() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/actuator/users/{id}'].delete").exists())
                .andExpect(jsonPath("$.paths['/actuator/users/{id}'].post").exists());
    }

    @Test
    void loginShouldBeDocumentedWithRealRequestAndResponseSchemas() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/login'].post.requestBody.content['application/json'].schema['$ref']")
                        .value("#/components/schemas/LoginRequest"))
                .andExpect(jsonPath("$.paths['/api/login'].post.responses['200'].content['application/json'].schema['$ref']")
                        .value("#/components/schemas/AuthResponse"))
                .andExpect(jsonPath("$.paths['/api/login'].post.responses['401']").exists())
                .andExpect(jsonPath("$.components.schemas.AuthResponse.properties.accessToken").exists())
                .andExpect(jsonPath("$.components.schemas.LoginRequest.properties.email").exists());
    }
}
