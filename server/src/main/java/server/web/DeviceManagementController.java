package server.web;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import server.commands.CommandNotFoundException;
import server.commands.CommandService;
import server.devices.DeviceService;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

@Controller
class DeviceManagementController {

    private static final String SUCCESS = "successMessage";
    private static final String ERROR = "errorMessage";
    private static final String DEVICE_REDIRECT = "redirect:/devices/";

    private final DeviceService deviceService;
    private final CommandService commandService;
    private final ObjectMapper objectMapper;

    DeviceManagementController(
            DeviceService deviceService,
            CommandService commandService,
            ObjectMapper objectMapper) {
        this.deviceService = deviceService;
        this.commandService = commandService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/devices/{id}/rename")
    String rename(
            @PathVariable("id") UUID id,
            @Valid @ModelAttribute RenameDeviceForm form,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return failure(id, bindingResult, redirectAttributes);
        }
        deviceService.rename(id, form.name().strip());
        redirectAttributes.addFlashAttribute(SUCCESS, "Назву змінено.");
        return DEVICE_REDIRECT + id;
    }

    @PostMapping("/devices/{id}/delete")
    String delete(@PathVariable("id") UUID id, RedirectAttributes redirectAttributes) {
        deviceService.delete(id);
        redirectAttributes.addFlashAttribute("success", "Пристрій видалено");
        return "redirect:/devices";
    }

    @PostMapping("/devices/{id}/commands/{commandId}/update")
    String updateCommand(
            @PathVariable("id") UUID id,
            @PathVariable("commandId") UUID commandId,
            @Valid @ModelAttribute EditCommandForm form,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return failure(id, bindingResult, redirectAttributes);
        }
        if (!isJson(form.argsSchema())) {
            redirectAttributes.addFlashAttribute(ERROR, "Схема аргументів має бути коректним JSON");
            return DEVICE_REDIRECT + id;
        }
        try {
            commandService.update(id, commandId, form.argsSchema(), form.requiredRole());
        } catch (CommandNotFoundException _) {
            return commandNotFound(id, redirectAttributes);
        }
        redirectAttributes.addFlashAttribute(SUCCESS, "Команду оновлено.");
        return DEVICE_REDIRECT + id;
    }

    @PostMapping("/devices/{id}/commands/{commandId}/delete")
    String deleteCommand(
            @PathVariable("id") UUID id,
            @PathVariable("commandId") UUID commandId,
            RedirectAttributes redirectAttributes) {
        try {
            commandService.delete(id, commandId);
        } catch (CommandNotFoundException _) {
            return commandNotFound(id, redirectAttributes);
        }
        redirectAttributes.addFlashAttribute(SUCCESS, "Команду видалено.");
        return DEVICE_REDIRECT + id;
    }

    private String failure(UUID id, BindingResult bindingResult, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute(ERROR, bindingResult.getAllErrors().getFirst().getDefaultMessage());
        return DEVICE_REDIRECT + id;
    }

    private String commandNotFound(UUID id, RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute(ERROR, "Команду не знайдено.");
        return DEVICE_REDIRECT + id;
    }

    private boolean isJson(String text) {
        try {
            objectMapper.readTree(text);
            return true;
        } catch (JacksonException _) {
            return false;
        }
    }
}
