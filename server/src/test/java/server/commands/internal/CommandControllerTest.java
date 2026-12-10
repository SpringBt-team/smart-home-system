package server.commands.internal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import server.commands.Command;
import server.commands.CommandAlreadyExistsException;
import server.commands.CommandNotFoundException;
import server.commands.CommandResponse;
import server.commands.CommandService;
import server.commands.RequiredRole;
import server.devices.AccessRole;
import server.devices.Device;
import server.devices.DeviceService;
import server.devices.DeviceNotFoundException;
import server.devices.DeviceType;
import server.users.UserAccount;
import server.users.UserService;

import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.test.util.ReflectionTestUtils;

@WebMvcTest(CommandController.class)
@AutoConfigureMockMvc(addFilters = false)
class CommandControllerTest {
    @Autowired
    MockMvc mockMvc;
    @MockitoBean
    CommandService commandService;

    @MockitoBean
    DeviceService deviceService;

    @MockitoBean
    UserService userService;

    private final Principal principal = () -> "olena@example.com";

    private final UUID currentUserId = UUID.randomUUID();

    private void currentUserHasRole(UUID deviceId, AccessRole role) {
        when(userService.findByEmail("olena@example.com")).thenReturn(new UserAccount(
                currentUserId, "olena@example.com", "Олена", Instant.parse("2026-01-01T00:00:00Z")));
        when(deviceService.findRole(deviceId, currentUserId)).thenReturn(Optional.of(role));
    }
    @Test
    void createCommandReturns201WithLocationAndBody() throws Exception {
        UUID deviceId = UUID.randomUUID();
        UUID commandId = UUID.randomUUID();
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        Device device = new Device("Лампа", DeviceType.LAMP, now);
        ReflectionTestUtils.setField(device, "id", deviceId);
        Command command = new Command(device, "set_brightness", "{}", RequiredRole.GUEST, now);
        ReflectionTestUtils.setField(command, "id", commandId);
        when(commandService.create(deviceId, "set_brightness", "{}", RequiredRole.GUEST))
            .thenReturn(CommandResponse.from(command));
        mockMvc.perform(post("/api/devices/{deviceId}/commands", deviceId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {"name": "set_brightness", "argsSchema": "{}", "requiredRole": "GUEST"}
                    """))
            .andExpect(status().isCreated())
            .andExpect(header().string("Location", "/api/devices/" + deviceId + "/commands/" + commandId))
            .andExpect(jsonPath("$.deviceId").value(deviceId.toString()))
            .andExpect(jsonPath("$.name").value("set_brightness"))
            .andExpect(jsonPath("$.requiredRole").value("GUEST"));
}
    @Test
    void createCommandReturns404WhenDeviceIsMissing() throws Exception {
        UUID deviceId = UUID.randomUUID();
        when(commandService.create(eq(deviceId), anyString(), anyString(), any(RequiredRole.class)))
        .thenThrow(new DeviceNotFoundException(deviceId));
        mockMvc.perform(post("/api/devices/{deviceId}/commands", deviceId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {"name": "turn_on", "argsSchema": "{}", "requiredRole": "GUEST"}
                    """))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404));
}
    @Test
    void createCommandReturns400WhenNameIsBlank() throws Exception {
        UUID deviceId = UUID.randomUUID();
        mockMvc.perform(post("/api/devices/{deviceId}/commands", deviceId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {"name": "", "argsSchema": "{}", "requiredRole": "GUEST"}
                    """))
            .andExpect(status().isBadRequest());
}
    @Test
    void createCommandReturns400WhenRequiredRoleIsMissing() throws Exception {
        UUID deviceId = UUID.randomUUID();
        mockMvc.perform(post("/api/devices/{deviceId}/commands", deviceId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {"name": "turn_on", "argsSchema": "{}"}
                    """))
            .andExpect(status().isBadRequest());
    }
    @Test
    void createCommandReturns409WhenNameAlreadyExists() throws Exception {
        UUID deviceId = UUID.randomUUID();
        when(commandService.create(eq(deviceId), eq("turn_on"), anyString(), any(RequiredRole.class)))
            .thenThrow(new CommandAlreadyExistsException(deviceId, "turn_on"));
        mockMvc.perform(post("/api/devices/{deviceId}/commands", deviceId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {"name": "turn_on", "argsSchema": "{}", "requiredRole": "GUEST"}
                    """))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409));
    }
    @Test
    void listCommandsReturns200WithAllCommands() throws Exception {
        UUID deviceId = UUID.randomUUID();
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        currentUserHasRole(deviceId, AccessRole.OWNER);
        when(commandService.findAllByDevice(deviceId, null)).thenReturn(List.of(
            CommandResponse.from(new Command(device(deviceId), "set_brightness", "{}", RequiredRole.OWNER, now)),
            CommandResponse.from(new Command(device(deviceId), "turn_on", "{}", RequiredRole.GUEST, now))));
        mockMvc.perform(get("/api/devices/{deviceId}/commands", deviceId).principal(principal))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].name").value("set_brightness"))
            .andExpect(jsonPath("$[1].name").value("turn_on"));
    }
    @Test
    void listCommandsPassesRequiredRoleFilter() throws Exception {
        UUID deviceId = UUID.randomUUID();
        currentUserHasRole(deviceId, AccessRole.OWNER);
        when(commandService.findAllByDevice(deviceId, RequiredRole.OWNER)).thenReturn(List.of(
            CommandResponse.from(new Command(device(deviceId), "set_mode", "{}", RequiredRole.OWNER, Instant.now()))));
        mockMvc.perform(get("/api/devices/{deviceId}/commands", deviceId).principal(principal).param("requiredRole", "OWNER"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].requiredRole").value("OWNER"));
    }
    @Test
    void listCommandsShowsGuestOnlyGuestCommands() throws Exception {
        UUID deviceId = UUID.randomUUID();
        currentUserHasRole(deviceId, AccessRole.GUEST);
        when(commandService.findAllByDevice(deviceId, RequiredRole.GUEST)).thenReturn(List.of(
            CommandResponse.from(new Command(device(deviceId), "turn_on", "{}", RequiredRole.GUEST, Instant.now()))));
        mockMvc.perform(get("/api/devices/{deviceId}/commands", deviceId).principal(principal).param("requiredRole", "OWNER"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1))
            .andExpect(jsonPath("$[0].requiredRole").value("GUEST"));
        verify(commandService).findAllByDevice(deviceId, RequiredRole.GUEST);
    }
    @Test
    void listCommandsReturns404WhenDeviceIsMissing() throws Exception {
        UUID deviceId = UUID.randomUUID();
        currentUserHasRole(deviceId, AccessRole.OWNER);
        when(commandService.findAllByDevice(deviceId, null)).thenThrow(new DeviceNotFoundException(deviceId));
        mockMvc.perform(get("/api/devices/{deviceId}/commands", deviceId).principal(principal))
            .andExpect(status().isNotFound());
    }
    @Test
    void updateCommandReturns204() throws Exception {
        UUID deviceId = UUID.randomUUID();
        UUID commandId = UUID.randomUUID();
        mockMvc.perform(put("/api/devices/{deviceId}/commands/{commandId}", deviceId, commandId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {"argsSchema": "{}", "requiredRole": "OWNER"}
                    """))
            .andExpect(status().isNoContent());
        verify(commandService).update(deviceId, commandId, "{}", RequiredRole.OWNER);
    }
    @Test
    void updateCommandReturns404WhenCommandIsMissing() throws Exception {
        UUID deviceId = UUID.randomUUID();
        UUID commandId = UUID.randomUUID();
        doThrow(new CommandNotFoundException(deviceId, commandId))
            .when(commandService).update(deviceId, commandId, "{}", RequiredRole.OWNER);
        mockMvc.perform(put("/api/devices/{deviceId}/commands/{commandId}", deviceId, commandId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {"argsSchema": "{}", "requiredRole": "OWNER"}
                    """))
            .andExpect(status().isNotFound());
    }
    @Test
    void updateCommandReturns400WhenRequiredRoleIsMissing() throws Exception {
        mockMvc.perform(put("/api/devices/{deviceId}/commands/{commandId}", UUID.randomUUID(), UUID.randomUUID())
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                    {"argsSchema": "{}"}
                    """))
            .andExpect(status().isBadRequest());
    }
    @Test
    void deleteCommandReturns204() throws Exception {
        UUID deviceId = UUID.randomUUID();
        UUID commandId = UUID.randomUUID();
        mockMvc.perform(delete("/api/devices/{deviceId}/commands/{commandId}", deviceId, commandId))
            .andExpect(status().isNoContent());
        verify(commandService).delete(deviceId, commandId);
    }
    @Test
    void deleteCommandReturns404WhenCommandIsMissing() throws Exception {
        UUID deviceId = UUID.randomUUID();
        UUID commandId = UUID.randomUUID();
        doThrow(new CommandNotFoundException(deviceId, commandId))
            .when(commandService).delete(deviceId, commandId);
        mockMvc.perform(delete("/api/devices/{deviceId}/commands/{commandId}", deviceId, commandId))
            .andExpect(status().isNotFound());
    }
    private static Device device(UUID id) {
        Device device = new Device("Лампа", DeviceType.LAMP, Instant.parse("2026-01-01T00:00:00Z"));
        ReflectionTestUtils.setField(device, "id", id);
        return device;
    }
}
