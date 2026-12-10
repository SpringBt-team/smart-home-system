package server.openapi;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import server.support.IntegrationTest;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class OpenApiTagsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void crossCuttingTagsShouldBeDeclaredWithDescriptions() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags[?(@.name=='" + ApiTags.AUDIT + "')].description").isNotEmpty())
                .andExpect(jsonPath("$.tags[?(@.name=='" + ApiTags.MONITORING + "')].description").isNotEmpty())
                .andExpect(jsonPath("$.tags[?(@.name=='" + ApiTags.CACHING + "')].description").isNotEmpty())
                .andExpect(jsonPath("$.tags[?(@.name=='" + ApiTags.EVENTS + "')].description").isNotEmpty())
                .andExpect(jsonPath("$.tags[?(@.name=='" + ApiTags.OWNER_ONLY + "')].description").isNotEmpty());
    }

    @Test
    void executeCommandShouldBeAuditedMonitoredCachedAndPublishEvent() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/devices/{deviceId}/commands/{commandId}/executions'].post.tags")
                        .value(hasItems("Виконання команд", ApiTags.AUDIT, ApiTags.MONITORING,
                                ApiTags.CACHING, ApiTags.EVENTS)));
    }

    @Test
    void accessGrantShouldBeOwnerOnlyAndAudited() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/devices/{id}/accesses'].post.tags")
                        .value(hasItems(ApiTags.OWNER_ONLY, ApiTags.AUDIT, ApiTags.EVENTS)))
                .andExpect(jsonPath("$.paths['/api/devices/{id}/accesses'].get.tags")
                        .value(not(hasItem(ApiTags.AUDIT))));
    }

    @Test
    void readOperationsShouldBeMonitoredAndCachedButNotAudited() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/devices'].get.tags")
                        .value(hasItems(ApiTags.MONITORING, ApiTags.CACHING)))
                .andExpect(jsonPath("$.paths['/api/devices'].get.tags").value(not(hasItem(ApiTags.AUDIT))))
                .andExpect(jsonPath("$.paths['/api/users/{id}'].get.tags").value(not(hasItem(ApiTags.AUDIT))));
    }

    @Test
    void userRegistrationShouldBeAudited() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/users'].post.tags").value(hasItem(ApiTags.AUDIT)));
    }
}
