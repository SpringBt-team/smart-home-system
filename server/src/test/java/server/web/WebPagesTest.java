package server.web;

import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import server.support.IntegrationTest;
import server.commands.CommandResponse;
import server.commands.CommandService;
import server.commands.RequiredRole;
import server.devices.AccessRole;
import server.devices.DeviceResponse;
import server.devices.DeviceService;
import server.devices.DeviceType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import server.users.User;
import server.users.UserService;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class WebPagesTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DeviceService deviceService;

    @Autowired
    private UserService userService;

    @Autowired
    private CommandService commandService;

    @Test
    void loginPageIsAvailableAndShowsLoginError() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/login").param("error", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"email\"")))
                .andExpect(content().string(containsString("name=\"password\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")))
                .andExpect(content().string(containsString(
                        "Неправильна адреса електронної пошти або пароль.")));
    }

    @Test
    void loginPageShowsLogoutMessage() throws Exception {
        mockMvc.perform(get("/login").param("logout", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "Ви успішно вийшли з облікового запису.")));
    }

    @Test
    void notFoundErrorUsesGenericErrorPage() throws Exception {
        mockMvc.perform(get("/error")
                        .accept(MediaType.TEXT_HTML)
                        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 404))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString(
                        "Сторінку або пристрій не знайдено.")));
    }

    @Test
    void forbiddenErrorUsesGenericErrorPage() throws Exception {
        mockMvc.perform(get("/error")
                        .accept(MediaType.TEXT_HTML)
                        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 403))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString(
                        "У вас немає прав для виконання цієї дії.")));
    }

    @Test
    void serverErrorUsesGenericErrorPage() throws Exception {
        mockMvc.perform(get("/error")
                        .accept(MediaType.TEXT_HTML)
                        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 503))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().string(containsString(
                        "Не вдалося виконати запит. Спробуйте ще раз пізніше.")))
                .andExpect(content().string(containsString("error-page__code\">503<")));
    }

    @Test
    void serverErrorPageShowsFiveHundredByDefault() throws Exception {
        mockMvc.perform(get("/error")
                        .accept(MediaType.TEXT_HTML)
                        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 500))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(containsString("error-page__code\">500<")));

        mockMvc.perform(get("/error").accept(MediaType.TEXT_HTML))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(containsString("error-page__code\">500<")));
    }

    @Test
    void rootRedirectsAuthenticatedUserToDeviceList() throws Exception {
        mockMvc.perform(get("/").with(user(userService.getUserByEmail("owner@example.com"))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/devices"));
    }

    @Test
    void rootRedirectsAnonymousUserToLogin() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void ownerCanViewDeviceAndCommandForm() throws Exception {
        DeviceResponse device = seedDevice();

        mockMvc.perform(get("/devices/{id}", device.id())
                        .with(user(userService.getUserByEmail("owner@example.com"))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(device.name())))
                .andExpect(content().string(containsString("Додати команду")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString("not-displayed"))));
    }

    @Test
    void guestCanViewDeviceButNotCommandForm() throws Exception {
        DeviceResponse device = seedDevice();

        mockMvc.perform(get("/devices/{id}", device.id())
                        .with(user(userService.getUserByEmail("guest@example.com"))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(device.name())))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString("Add command"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString("Додати команду"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString("not-displayed"))));
    }

    @Test
    void guestCannotPostCommandDirectly() throws Exception {
        DeviceResponse device = seedDevice();
        var guest = userService.getUserByEmail("guest@example.com");

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/devices/{id}/commands", device.id())
                        .with(user(guest))
                        .with(csrf())
                        .param("name", "")
                        .param("argsSchema", "{}")
                        .param("requiredRole", "GUEST"))
                .andExpect(status().isForbidden());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/devices/{id}/commands", device.id())
                        .with(user(guest))
                        .with(csrf())
                        .param("name", "guest_command")
                        .param("argsSchema", "{}")
                        .param("requiredRole", "GUEST"))
                .andExpect(status().isForbidden());
    }

    @Test
    void foreignAndMissingDevicesReturnNotFound() throws Exception {
        DeviceResponse foreignDevice = deviceService.create(
                "Foreign device",
                DeviceType.LAMP,
                userService.getUserByEmail("stranger@example.com").getId());

        mockMvc.perform(get("/devices/{id}", foreignDevice.id())
                        .with(user(userService.getUserByEmail("guest@example.com"))))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/devices/{id}", UUID.randomUUID())
                        .with(user(userService.getUserByEmail("guest@example.com"))))
                .andExpect(status().isNotFound());
    }

    @Test
    void ownerExecutesCommandFromPageAndSeesItInJournal() throws Exception {
        DeviceResponse device = ownedDevice();
        CommandResponse turnOn = createCommand(device, "turn_on", "{}");
        User owner = userService.getUserByEmail("owner@example.com");

        mockMvc.perform(post("/devices/{id}/commands/{commandId}/execute", device.id(), turnOn.id())
                        .with(user(owner)).with(csrf())
                        .param("args", "{}"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("successMessage", "Команду «turn_on» виконано"));

        mockMvc.perform(get("/devices/{id}", device.id()).with(user(owner)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Журнал виконання")))
                .andExpect(content().string(containsString("Виконати")))
                .andExpect(content().string(containsString("SUCCESS")));
    }

    @Test
    void executeReportsMalformedJsonAndSchemaViolations() throws Exception {
        DeviceResponse device = ownedDevice();
        CommandResponse brightness = createCommand(device, "set_brightness",
                "{\"type\":\"object\",\"properties\":{\"brightness\":{\"type\":\"integer\"}},"
                        + "\"required\":[\"brightness\"],\"additionalProperties\":false}");
        User owner = userService.getUserByEmail("owner@example.com");

        mockMvc.perform(post("/devices/{id}/commands/{commandId}/execute", device.id(), brightness.id())
                        .with(user(owner)).with(csrf())
                        .param("args", "not json"))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("errorMessage", "Аргументи мають бути коректним JSON-об'єктом"));

        mockMvc.perform(post("/devices/{id}/commands/{commandId}/execute", device.id(), brightness.id())
                        .with(user(owner)).with(csrf())
                        .param("args", "{\"brightness\":\"high\"}"))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("errorMessage", containsString("brightness")));

        mockMvc.perform(post("/devices/{id}/commands/{commandId}/execute", device.id(), brightness.id())
                        .with(user(owner)).with(csrf())
                        .param("args", "{\"brightness\":150}"))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("errorMessage", containsString("brightness")));

        mockMvc.perform(post("/devices/{id}/commands/{commandId}/execute", device.id(), brightness.id())
                        .with(user(owner)).with(csrf())
                        .param("args", "{\"brightness\": 50}"))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("successMessage", "Команду «set_brightness» виконано"));
    }

    @Test
    void ownerGrantsAndRevokesAccessFromPage() throws Exception {
        DeviceResponse device = ownedDevice();
        User owner = userService.getUserByEmail("owner@example.com");
        User stranger = userService.getUserByEmail("stranger@example.com");

        mockMvc.perform(post("/devices/{id}/accesses", device.id())
                        .with(user(owner)).with(csrf())
                        .param("email", "stranger@example.com")
                        .param("role", AccessRole.GUEST.name()))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("successMessage",
                        "Доступ надано користувачу stranger@example.com"));
        org.assertj.core.api.Assertions.assertThat(deviceService.getWithAccesses(device.id()).accesses()).hasSize(2);

        mockMvc.perform(post("/devices/{id}/accesses", device.id())
                        .with(user(owner)).with(csrf())
                        .param("email", "stranger@example.com")
                        .param("role", AccessRole.GUEST.name()))
                .andExpect(flash().attributeExists("errorMessage"));

        mockMvc.perform(post("/devices/{id}/accesses", device.id())
                        .with(user(owner)).with(csrf())
                        .param("email", "nobody@example.com")
                        .param("role", AccessRole.GUEST.name()))
                .andExpect(flash().attribute("errorMessage", "Користувача з таким email не знайдено"));

        mockMvc.perform(get("/devices/{id}", device.id()).with(user(owner)))
                .andExpect(content().string(containsString("stranger@example.com")))
                .andExpect(content().string(containsString("Надати доступ")));

        mockMvc.perform(post("/devices/{id}/accesses/{userId}/revoke", device.id(), stranger.getId())
                        .with(user(owner)).with(csrf()))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("successMessage", "Доступ відкликано"));
        org.assertj.core.api.Assertions.assertThat(deviceService.getWithAccesses(device.id()).accesses()).hasSize(1);
    }

    @Test
    void lastOwnerCannotRevokeOwnAccessFromPage() throws Exception {
        DeviceResponse device = ownedDevice();
        User owner = userService.getUserByEmail("owner@example.com");

        mockMvc.perform(post("/devices/{id}/accesses/{userId}/revoke", device.id(), owner.getId())
                        .with(user(owner)).with(csrf()))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("errorMessage",
                        "Не можна відкликати доступ в останнього власника пристрою"));
    }

    @Test
    void guestSeesExecuteButtonsButCannotManageAccessOrExecuteWithoutAccess() throws Exception {
        DeviceResponse device = ownedDevice();
        CommandResponse turnOn = createCommand(device, "turn_on", "{}");
        User owner = userService.getUserByEmail("owner@example.com");
        User guest = userService.getUserByEmail("guest@example.com");
        User stranger = userService.getUserByEmail("stranger@example.com");
        mockMvc.perform(post("/devices/{id}/accesses", device.id())
                        .with(user(owner)).with(csrf())
                        .param("email", "guest@example.com")
                        .param("role", AccessRole.GUEST.name()))
                .andExpect(flash().attributeExists("successMessage"));

        mockMvc.perform(get("/devices/{id}", device.id()).with(user(guest)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Виконати")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Надати доступ"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Відкликати"))));

        mockMvc.perform(post("/devices/{id}/accesses", device.id())
                        .with(user(guest)).with(csrf())
                        .param("email", "stranger@example.com")
                        .param("role", AccessRole.OWNER.name()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/devices/{id}/commands/{commandId}/execute", device.id(), turnOn.id())
                        .with(user(stranger)).with(csrf())
                        .param("args", "{}"))
                .andExpect(status().isForbidden());
    }

    private CommandResponse createCommand(DeviceResponse device, String name, String argsSchema) {
        User owner = userService.getUserByEmail("owner@example.com");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(owner, null, owner.getAuthorities()));
        try {
            return commandService.create(device.id(), name, argsSchema, RequiredRole.GUEST);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private DeviceResponse ownedDevice() {
        return deviceService.create("Page Lamp " + UUID.randomUUID(), DeviceType.LAMP,
                userService.getUserByEmail("owner@example.com").getId());
    }

    private DeviceResponse seedDevice() {
        return deviceService.findAll(null).stream()
                .filter(device -> "Seed Lamp".equals(device.name()))
                .findFirst()
                .orElseThrow();
    }
}
