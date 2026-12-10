package server.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import server.commands.CommandResponse;
import server.commands.CommandService;
import server.commands.RequiredRole;
import server.devices.AccessRole;
import server.devices.DeviceAccessManager;
import server.devices.DeviceNotFoundException;
import server.devices.DeviceResponse;
import server.devices.DeviceService;
import server.devices.DeviceType;
import server.support.IntegrationTest;
import server.users.User;
import server.users.UserService;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
class DeviceManagementPagesTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DeviceService deviceService;

    @Autowired
    private CommandService commandService;

    @Autowired
    private UserService userService;

    @Autowired
    private DeviceAccessManager accessManager;

    @Test
    void ownerSeesManagementControlsGuestDoesNot() throws Exception {
        DeviceResponse device = ownedDevice();
        CommandResponse command = createCommand(device, "toggle");

        mockMvc.perform(get("/devices/{id}", device.id()).with(user(owner())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/devices/" + device.id() + "/rename")))
                .andExpect(content().string(containsString("/devices/" + device.id() + "/delete")))
                .andExpect(content().string(containsString(
                        "/devices/" + device.id() + "/commands/" + command.id() + "/update")))
                .andExpect(content().string(containsString(
                        "/devices/" + device.id() + "/commands/" + command.id() + "/delete")))
                .andExpect(content().string(containsString("<option value=\"GUEST\" selected=\"selected\"")));

        shareWithGuest(device);
        mockMvc.perform(get("/devices/{id}", device.id()).with(user(guest())))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("/rename"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("/delete"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("/update"))));
    }

    @Test
    void ownerRenamesDevice() throws Exception {
        DeviceResponse device = ownedDevice();

        mockMvc.perform(post("/devices/{id}/rename", device.id()).with(user(owner())).with(csrf())
                        .param("name", "  Нова назва  "))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("successMessage", "Назву змінено."));

        assertThat(deviceService.findById(device.id()).name()).isEqualTo("Нова назва");
    }

    @Test
    void renameWithBlankNameIsRejectedWithMessage() throws Exception {
        DeviceResponse device = ownedDevice();

        mockMvc.perform(post("/devices/{id}/rename", device.id()).with(user(owner())).with(csrf())
                        .param("name", "   "))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("errorMessage", "Вкажіть назву пристрою"));

        assertThat(deviceService.findById(device.id()).name()).isEqualTo(device.name());
    }

    @Test
    void guestCannotRenameOrDeleteDevice() throws Exception {
        DeviceResponse device = ownedDevice();
        shareWithGuest(device);

        mockMvc.perform(post("/devices/{id}/rename", device.id()).with(user(guest())).with(csrf())
                        .param("name", "Хакнуто"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/devices/{id}/delete", device.id()).with(user(guest())).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(deviceService.findById(device.id()).name()).isEqualTo(device.name());
    }

    @Test
    void ownerDeletesDeviceAndLandsOnList() throws Exception {
        DeviceResponse device = ownedDevice();

        mockMvc.perform(post("/devices/{id}/delete", device.id()).with(user(owner())).with(csrf()))
                .andExpect(redirectedUrl("/devices"))
                .andExpect(flash().attribute("success", "Пристрій видалено"));

        UUID deletedId = device.id();

        assertThatThrownBy(() -> deviceService.findById(deletedId))
                .isInstanceOf(DeviceNotFoundException.class);
    }

    @Test
    void ownerEditsCommand() throws Exception {
        DeviceResponse device = ownedDevice();
        CommandResponse command = createCommand(device, "dim");

        mockMvc.perform(post("/devices/{id}/commands/{commandId}/update", device.id(), command.id())
                        .with(user(owner())).with(csrf())
                        .param("argsSchema", "{\"type\":\"object\"}")
                        .param("requiredRole", "OWNER"))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("successMessage", "Команду оновлено."));

        CommandResponse updated = commandService.findAllByDevice(device.id(), null).getFirst();
        assertThat(updated.requiredRole()).isEqualTo("OWNER");
        assertThat(updated.argsSchema()).contains("object");
    }

    @Test
    void editingCommandWithMalformedSchemaIsRejected() throws Exception {
        DeviceResponse device = ownedDevice();
        CommandResponse command = createCommand(device, "dim");

        mockMvc.perform(post("/devices/{id}/commands/{commandId}/update", device.id(), command.id())
                        .with(user(owner())).with(csrf())
                        .param("argsSchema", "{not json")
                        .param("requiredRole", "GUEST"))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("errorMessage", "Схема аргументів має бути коректним JSON"));
    }

    @Test
    void renamingOrDeletingUnknownDeviceIsForbiddenLikeAForeignOne() throws Exception {
        UUID unknown = UUID.randomUUID();

        mockMvc.perform(post("/devices/{id}/rename", unknown).with(user(owner())).with(csrf())
                        .param("name", "Ніщо"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/devices/{id}/delete", unknown).with(user(owner())).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    void ownerDeletesCommand() throws Exception {
        DeviceResponse device = ownedDevice();
        CommandResponse command = createCommand(device, "dim");

        mockMvc.perform(post("/devices/{id}/commands/{commandId}/delete", device.id(), command.id())
                        .with(user(owner())).with(csrf()))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("successMessage", "Команду видалено."));

        assertThat(commandService.findAllByDevice(device.id(), null)).isEmpty();
    }

    @Test
    void guestCannotEditOrDeleteCommand() throws Exception {
        DeviceResponse device = ownedDevice();
        CommandResponse command = createCommand(device, "dim");
        shareWithGuest(device);

        mockMvc.perform(post("/devices/{id}/commands/{commandId}/update", device.id(), command.id())
                        .with(user(guest())).with(csrf())
                        .param("argsSchema", "{}")
                        .param("requiredRole", "GUEST"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/devices/{id}/commands/{commandId}/delete", device.id(), command.id())
                        .with(user(guest())).with(csrf()))
                .andExpect(status().isForbidden());

        assertThat(commandService.findAllByDevice(device.id(), null)).hasSize(1);
    }

    @Test
    void managingUnknownCommandShowsErrorMessage() throws Exception {
        DeviceResponse device = ownedDevice();

        mockMvc.perform(post("/devices/{id}/commands/{commandId}/delete", device.id(), UUID.randomUUID())
                        .with(user(owner())).with(csrf()))
                .andExpect(redirectedUrl("/devices/" + device.id()))
                .andExpect(flash().attribute("errorMessage", "Команду не знайдено."));
    }

    private User owner() {
        return userService.getUserByEmail("owner@example.com");
    }

    private User guest() {
        return userService.getUserByEmail("guest@example.com");
    }

    private DeviceResponse ownedDevice() {
        return deviceService.create("Managed Lamp " + UUID.randomUUID(), DeviceType.LAMP, owner().getId());
    }

    private void shareWithGuest(DeviceResponse device) {
        authenticateAsOwner();
        try {
            accessManager.grant(device.id(), "guest@example.com", AccessRole.GUEST, owner().getId());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private CommandResponse createCommand(DeviceResponse device, String name) {
        authenticateAsOwner();
        try {
            return commandService.create(device.id(), name, "{}", RequiredRole.GUEST);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    private void authenticateAsOwner() {
        User owner = owner();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(owner, null, owner.getAuthorities()));
    }
}
