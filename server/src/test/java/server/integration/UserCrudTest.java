package server.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import server.support.IntegrationTest;
import server.support.SeedData;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class UserCrudTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Value("${actuator.admin.password}")
    private String adminPassword;

    @Test
    void adminCrudShouldPersistEachOperationAndHashPassword() throws Exception {
        String email = "crud-user@example.com";
        String password = "Passw0rd456";
        String createBody = mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson(email, password, "CRUD User")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andReturn().getResponse().getContentAsString();
        UUID userId = UUID.fromString(JsonPath.read(createBody, "$.id"));

        assertThat(jdbc.sql("select count(*) from users where id = ? and email = ? and name = ?")
                .param(userId).param(email).param("CRUD User").query(Integer.class).single()).isEqualTo(1);
        String passwordHash = jdbc.sql("select password_hash from users where id = ?")
                .param(userId).query(String.class).single();
        assertThat(passwordHash).isNotEqualTo(password).isNotBlank();

        mockMvc.perform(get("/actuator/users/{id}", userId).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.name").value("CRUD User"));

        mockMvc.perform(get("/actuator/users").queryParam("query", email).with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(userId.toString()))
                .andExpect(jsonPath("$[0].email").value(email));

        mockMvc.perform(post("/actuator/users/{id}", userId)
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Renamed CRUD User\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed CRUD User"));
        assertThat(jdbc.sql("select count(*) from users where id = ? and name = ?")
                .param(userId).param("Renamed CRUD User").query(Integer.class).single()).isEqualTo(1);

        mockMvc.perform(delete("/actuator/users/{id}", userId).with(admin()))
                .andExpect(status().isNoContent());
        assertThat(jdbc.sql("select count(*) from users where id = ?")
                .param(userId).query(Integer.class).single()).isZero();
    }

    @Test
    void usersEndpointShouldRejectEveryoneExceptAdmin() throws Exception {
        UUID ownerId = jdbc.sql("select id from users where email = ?")
                .param(SeedData.OWNER_EMAIL).query(UUID.class).single();
        int initialCount = userCount();

        mockMvc.perform(get("/actuator/users")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/users").with(httpBasic(SeedData.OWNER_EMAIL, SeedData.PASSWORD)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/users").header(HttpHeaders.AUTHORIZATION, bearerToken(SeedData.OWNER_EMAIL)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/actuator/users/{id}", ownerId)
                        .header(HttpHeaders.AUTHORIZATION, bearerToken(SeedData.OWNER_EMAIL)))
                .andExpect(status().isUnauthorized());

        assertThat(userCount()).isEqualTo(initialCount);
    }

    @Test
    void renameShouldRejectBlankName() throws Exception {
        UUID ownerId = jdbc.sql("select id from users where email = ?")
                .param(SeedData.OWNER_EMAIL).query(UUID.class).single();

        mockMvc.perform(post("/actuator/users/{id}", ownerId)
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \"}"))
                .andExpect(status().isBadRequest());
        assertThat(jdbc.sql("select name from users where id = ?").param(ownerId).query(String.class).single())
                .isNotBlank();
    }

    @Test
    void registrationFailuresShouldNotChangeUserCount() throws Exception {
        int initialCount = userCount();

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("not-an-email", "Passw0rd456", "Invalid Email")))
                .andExpect(status().isBadRequest());
        assertThat(userCount()).isEqualTo(initialCount);

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson("short-password@example.com", "short", "Short Password")))
                .andExpect(status().isBadRequest());
        assertThat(userCount()).isEqualTo(initialCount);

        mockMvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(userJson(SeedData.OWNER_EMAIL, SeedData.PASSWORD, "Duplicate User")))
                .andExpect(status().isConflict());
        assertThat(userCount()).isEqualTo(initialCount);
    }

    @Test
    void unknownUserOperationsShouldReturnNotFoundWithoutChangingUserCount() throws Exception {
        UUID unknownId = UUID.randomUUID();
        int initialCount = userCount();

        mockMvc.perform(get("/actuator/users/{id}", unknownId).with(admin()))
                .andExpect(status().isNotFound());
        assertThat(userCount()).isEqualTo(initialCount);

        mockMvc.perform(post("/actuator/users/{id}", unknownId)
                        .with(admin())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Unknown User\"}"))
                .andExpect(status().isNotFound());
        assertThat(userCount()).isEqualTo(initialCount);

        mockMvc.perform(delete("/actuator/users/{id}", unknownId).with(admin()))
                .andExpect(status().isNotFound());
        assertThat(userCount()).isEqualTo(initialCount);
    }

    private String bearerToken(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + SeedData.PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return "Bearer " + JsonPath.read(result.getResponse().getContentAsString(), "$.accessToken");
    }

    private RequestPostProcessor admin() {
        return httpBasic("admin", adminPassword);
    }

    private int userCount() {
        return jdbc.sql("select count(*) from users").query(Integer.class).single();
    }

    private String userJson(String email, String password, String name) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\",\"name\":\"" + name + "\"}";
    }
}
