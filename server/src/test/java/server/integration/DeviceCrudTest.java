package server.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import server.support.IntegrationTest;
import server.support.SeedData;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class DeviceCrudTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Test
    void crudShouldPersistOwnedDevicesAndSupportFiltering() throws Exception {
        String token = bearerToken();
        UUID ownerId = userId(SeedData.OWNER_EMAIL);

        UUID lampDeviceId = createDevice(token, "CRUD Lamp", "LAMP");
        assertThat(jdbc.sql("select count(*) from devices where id = ? and name = ? and type = ?")
                .param(lampDeviceId).param("CRUD Lamp").param("LAMP")
                .query(Integer.class).single()).isEqualTo(1);
        assertThat(accessCount(lampDeviceId)).isEqualTo(1);

        UUID kettleDeviceId = createDevice(token, "CRUD Kettle", "KETTLE");
        assertThat(jdbc.sql("select count(*) from devices where id = ? and name = ? and type = ?")
                .param(kettleDeviceId).param("CRUD Kettle").param("KETTLE")
                .query(Integer.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("select count(*) from device_accesses where device_id = ? and user_id = ? and role = ?")
                .param(kettleDeviceId).param(ownerId).param("OWNER")
                .query(Integer.class).single()).isEqualTo(1);

        mockMvc.perform(get("/api/devices")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.hasItem(lampDeviceId.toString())))
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.hasItem(kettleDeviceId.toString())));
        assertThat(jdbc.sql("select count(*) from devices where id in (?, ?)")
                .param(lampDeviceId).param(kettleDeviceId).query(Integer.class).single()).isEqualTo(2);

        mockMvc.perform(get("/api/devices").queryParam("type", "LAMP")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.hasItem(lampDeviceId.toString())))
                .andExpect(jsonPath("$[*].id", org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.hasItem(kettleDeviceId.toString()))));
        assertThat(jdbc.sql("select count(*) from devices where id = ? and type = 'LAMP'")
                .param(lampDeviceId).query(Integer.class).single()).isEqualTo(1);

        mockMvc.perform(get("/api/devices/{id}", kettleDeviceId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("CRUD Kettle"))
                .andExpect(jsonPath("$.type").value("KETTLE"));
        assertThat(jdbc.sql("select count(*) from devices where id = ? and name = ? and type = ?")
                .param(kettleDeviceId).param("CRUD Kettle").param("KETTLE")
                .query(Integer.class).single()).isEqualTo(1);

        mockMvc.perform(put("/api/devices/{id}", kettleDeviceId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Renamed CRUD Kettle\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed CRUD Kettle"));
        assertThat(jdbc.sql("select count(*) from devices where id = ? and name = ?")
                .param(kettleDeviceId).param("Renamed CRUD Kettle")
                .query(Integer.class).single()).isEqualTo(1);

        mockMvc.perform(delete("/api/devices/{id}", kettleDeviceId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNoContent());
        assertThat(jdbc.sql("select count(*) from devices where id = ?")
                .param(kettleDeviceId).query(Integer.class).single()).isZero();
        assertThat(accessCount(kettleDeviceId)).isZero();

        mockMvc.perform(delete("/api/devices/{id}", lampDeviceId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNoContent());
        assertThat(jdbc.sql("select count(*) from devices where id = ?")
                .param(lampDeviceId).query(Integer.class).single()).isZero();
        assertThat(accessCount(lampDeviceId)).isZero();
    }

    @Test
    void invalidDeviceCreationShouldReturnBadRequestWithoutChangingRowCounts() throws Exception {
        String token = bearerToken();
        int initialDeviceCount = deviceCount();
        int initialAccessCount = accessCount();

        mockMvc.perform(post("/api/devices")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"type\":\"LAMP\"}"))
                .andExpect(status().isBadRequest());
        assertRowCounts(initialDeviceCount, initialAccessCount);

        mockMvc.perform(post("/api/devices")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Missing Type Device\"}"))
                .andExpect(status().isBadRequest());
        assertRowCounts(initialDeviceCount, initialAccessCount);
    }

    @Test
    void unknownDeviceReadsAreNotFoundAndOwnerOnlyWritesAreForbiddenWithoutChangingRowCounts() throws Exception {
        String token = bearerToken();
        UUID unknownId = UUID.randomUUID();
        int initialDeviceCount = deviceCount();
        int initialAccessCount = accessCount();

        mockMvc.perform(get("/api/devices/{id}", unknownId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());
        assertRowCounts(initialDeviceCount, initialAccessCount);

        mockMvc.perform(put("/api/devices/{id}", unknownId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Unknown Device\"}"))
                .andExpect(status().isForbidden());
        assertRowCounts(initialDeviceCount, initialAccessCount);

        mockMvc.perform(delete("/api/devices/{id}", unknownId)
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isForbidden());
        assertRowCounts(initialDeviceCount, initialAccessCount);
    }

    private UUID createDevice(String token, String name, String type) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/devices")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"type\":\"" + type + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(name))
                .andReturn();
        return UUID.fromString(JsonPath.read(result.getResponse().getContentAsString(), "$.id"));
    }

    private String bearerToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + SeedData.OWNER_EMAIL
                                + "\",\"password\":\"" + SeedData.PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return "Bearer " + JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private UUID userId(String email) {
        return jdbc.sql("select id from users where email = ?")
                .param(email).query(UUID.class).single();
    }

    private int deviceCount() {
        return jdbc.sql("select count(*) from devices").query(Integer.class).single();
    }

    private int accessCount() {
        return jdbc.sql("select count(*) from device_accesses").query(Integer.class).single();
    }

    private int accessCount(UUID deviceId) {
        return jdbc.sql("select count(*) from device_accesses where device_id = ?")
                .param(deviceId).query(Integer.class).single();
    }

    private void assertRowCounts(int expectedDeviceCount, int expectedAccessCount) {
        assertThat(deviceCount()).isEqualTo(expectedDeviceCount);
        assertThat(accessCount()).isEqualTo(expectedAccessCount);
    }
}
