package server.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import server.support.IntegrationTest;
import server.users.UserService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class RegistrationPageTest {

    private static final String PASSWORD = "Passw0rd123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    @Test
    void registrationPageIsPublicAndShowsTheForm() throws Exception {
        mockMvc.perform(get("/register"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"email\"")))
                .andExpect(content().string(containsString("name=\"password\"")))
                .andExpect(content().string(containsString("name=\"name\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void loginPageLinksToRegistration() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(content().string(containsString("href=\"/register\"")));
    }

    @Test
    void loginPageAnnouncesSuccessfulRegistration() throws Exception {
        mockMvc.perform(get("/login").param("registered", ""))
                .andExpect(content().string(containsString("Обліковий запис створено")));
    }

    @Test
    void validRegistrationCreatesUserAndRedirectsToLogin() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("email", "new.web.user@example.com")
                        .param("password", PASSWORD)
                        .param("name", "Нова Людина"))
                .andExpect(redirectedUrl("/login?registered"));

        assertThat(userService.findByEmail("new.web.user@example.com").name()).isEqualTo("Нова Людина");
    }

    @Test
    void invalidFormShowsFieldErrorsAndCreatesNothing() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("email", "not-an-email")
                        .param("password", "short")
                        .param("name", " "))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Некоректний формат email")))
                .andExpect(content().string(containsString("Пароль має містити від 8 до 72 символів")))
                .andExpect(content().string(containsString("Ім&#39;я є обов&#39;язковим")));
    }

    @Test
    void duplicateEmailShowsFriendlyError() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                        .param("email", "owner@example.com")
                        .param("password", PASSWORD)
                        .param("name", "Двійник"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Користувач з таким email уже існує")))
                .andExpect(content().string(containsString("value=\"owner@example.com\"")));
    }

    @Test
    void registrationWithoutCsrfTokenIsForbidden() throws Exception {
        mockMvc.perform(post("/register")
                        .param("email", "csrf@example.com")
                        .param("password", PASSWORD)
                        .param("name", "Csrf"))
                .andExpect(status().isForbidden());
    }
}
