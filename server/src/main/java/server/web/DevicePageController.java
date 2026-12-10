package server.web;

import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import server.commands.CommandAlreadyExistsException;
import server.commands.CommandService;
import server.commands.RequiredRole;
import server.devices.AccessRole;
import server.devices.DeviceSummary;
import server.devices.DeviceNotFoundException;
import server.devices.DeviceService;
import server.executions.CommandExecutionResponse;
import server.executions.CommandExecutionService;
import server.users.UserAccount;
import server.users.UserService;
import tools.jackson.databind.ObjectMapper;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@Controller
class DevicePageController {
    private static final String COMMAND_FORM = "commandForm";
    private static final String DEVICE_VIEW = "devices/details";
    private static final int JOURNAL_SIZE = 10;

    private final DeviceService deviceService;
    private final CommandService commandService;
    private final UserService userService;
    private final CommandExecutionService executionService;
    private final ObjectMapper objectMapper;

    DevicePageController(
            DeviceService deviceService,
            CommandService commandService,
            UserService userService,
            CommandExecutionService executionService,
            ObjectMapper objectMapper) {
        this.deviceService = deviceService;
        this.commandService = commandService;
        this.userService = userService;
        this.executionService = executionService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/devices/{id}")
    String details(
            @PathVariable("id") UUID id,
            Principal principal,
            Model model) {
        DeviceSummary device = deviceService.findById(id);
        UserAccount user = userService.findByEmail(principal.getName());
        AccessRole accessRole = deviceService.findRole(id, user.id())
                .orElseThrow(() -> new DeviceNotFoundException(id));
        boolean isOwner = accessRole == AccessRole.OWNER;

        model.addAttribute("device", device);
        model.addAttribute("isOwner", isOwner);
        model.addAttribute("commands", commandService.findAllByDevice(
                id, isOwner ? null : RequiredRole.GUEST));
        model.addAttribute("journal", executionService
                .findJournal(id, isOwner ? null : user.id()).stream()
                .limit(JOURNAL_SIZE)
                .map(this::journalRow)
                .toList());
        if (isOwner) {
            model.addAttribute("accesses", accessRows(id));
            model.addAttribute("roles", AccessRole.values());
            model.addAttribute("commandRoles", RequiredRole.values());
        }
        if (!model.containsAttribute(COMMAND_FORM)) {
            model.addAttribute(COMMAND_FORM, DeviceCommandForm.empty());
        }
        return DEVICE_VIEW;
    }

    private JournalRow journalRow(CommandExecutionResponse execution) {
        return new JournalRow(execution.commandName(), execution.executedByEmail(), execution.requestedAt(),
                objectMapper.writeValueAsString(execution.args()), execution.status(), execution.message());
    }

    private List<AccessRow> accessRows(UUID deviceId) {
        return deviceService.getWithAccesses(deviceId).accesses().stream()
                .map(access -> {
                    UserAccount holder = userService.findById(access.userId());
                    return new AccessRow(holder.id(), holder.email(), holder.name(), access.role());
                })
                .toList();
    }

    @PostMapping("/devices/{id}/commands")
    @PreAuthorize("@deviceAccessChecker.isOwner(#id, authentication)")
    String addCommand(
            @PathVariable("id") UUID id,
            @Valid @ModelAttribute(COMMAND_FORM) DeviceCommandForm form,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return redirectWithErrors(id, form, bindingResult, redirectAttributes);
        }

        try {
            commandService.create(id, form.name(), form.argsSchema(), form.requiredRole());
        } catch (CommandAlreadyExistsException _) {
            bindingResult.rejectValue("name", "command.duplicate",
                    "Команда з такою назвою вже існує");
            return redirectWithErrors(id, form, bindingResult, redirectAttributes);
        }

        redirectAttributes.addFlashAttribute("successMessage", "Команду додано.");
        return "redirect:/devices/" + id;
    }

    private String redirectWithErrors(
            UUID id,
            DeviceCommandForm form,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute(COMMAND_FORM, form);
        redirectAttributes.addFlashAttribute(
                BindingResult.MODEL_KEY_PREFIX + COMMAND_FORM, bindingResult);
        return "redirect:/devices/" + id;
    }
}
