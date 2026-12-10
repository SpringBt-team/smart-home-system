package server.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import server.devices.AccessAlreadyGrantedException;
import server.devices.AccessRole;
import server.devices.DeviceAccessManager;
import server.devices.DeviceAccessNotFoundException;
import server.devices.LastOwnerRevocationException;
import server.executions.CommandExecutionResponse;
import server.executions.CommandExecutionService;
import server.executions.ExecutionStatus;
import server.executions.InvalidCommandArgsException;
import server.executions.UnsupportedCommandException;
import server.users.UserNotFoundException;
import server.users.UserService;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.security.Principal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Controller
class DeviceOperationsController {

    private static final String SUCCESS = "successMessage";
    private static final String ERROR = "errorMessage";
    private static final TypeReference<Map<String, Object>> ARGS_TYPE = new TypeReference<>() {
    };

    private final CommandExecutionService executionService;
    private final DeviceAccessManager accessManager;
    private final UserService userService;
    private final ObjectMapper objectMapper;

    DeviceOperationsController(
            CommandExecutionService executionService,
            DeviceAccessManager accessManager,
            UserService userService,
            ObjectMapper objectMapper) {
        this.executionService = executionService;
        this.accessManager = accessManager;
        this.userService = userService;
        this.objectMapper = objectMapper;
    }

    @PostMapping("/devices/{id}/commands/{commandId}/execute")
    String execute(
            @PathVariable("id") UUID id,
            @PathVariable("commandId") UUID commandId,
            @RequestParam(name = "args", defaultValue = "{}") String args,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        Optional<Map<String, Object>> parsedArgs = parseArgs(args);
        if (parsedArgs.isEmpty()) {
            redirectAttributes.addFlashAttribute(ERROR, "Аргументи мають бути коректним JSON-об'єктом");
            return redirectToDevice(id);
        }
        UUID userId = userService.findByEmail(principal.getName()).id();
        try {
            CommandExecutionResponse execution = executionService.execute(id, commandId, userId, parsedArgs.get());
            if (ExecutionStatus.SUCCESS.name().equals(execution.status())) {
                redirectAttributes.addFlashAttribute(SUCCESS,
                        "Команду «" + execution.commandName() + "» виконано");
            } else {
                redirectAttributes.addFlashAttribute(ERROR,
                        "Команда «" + execution.commandName() + "» завершилась зі статусом " + execution.status());
            }
        } catch (InvalidCommandArgsException exception) {
            redirectAttributes.addFlashAttribute(ERROR, describe(exception));
        } catch (UnsupportedCommandException exception) {
            redirectAttributes.addFlashAttribute(ERROR, exception.getMessage());
        }
        return redirectToDevice(id);
    }

    @PostMapping("/devices/{id}/accesses")
    @PreAuthorize("@deviceAccessChecker.isOwner(#id, authentication)")
    String grant(
            @PathVariable("id") UUID id,
            @RequestParam("email") String email,
            @RequestParam("role") AccessRole role,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        if (!StringUtils.hasText(email)) {
            redirectAttributes.addFlashAttribute(ERROR, "Вкажіть email користувача");
            return redirectToDevice(id);
        }
        UUID grantedById = userService.findByEmail(principal.getName()).id();
        try {
            accessManager.grant(id, email.strip(), role, grantedById);
            redirectAttributes.addFlashAttribute(SUCCESS, "Доступ надано користувачу " + email.strip());
        } catch (UserNotFoundException _) {
            redirectAttributes.addFlashAttribute(ERROR, "Користувача з таким email не знайдено");
        } catch (AccessAlreadyGrantedException _) {
            redirectAttributes.addFlashAttribute(ERROR,
                    "Цей користувач уже має доступ; щоб змінити роль, спершу відкличте доступ");
        }
        return redirectToDevice(id);
    }

    @PostMapping("/devices/{id}/accesses/{userId}/revoke")
    @PreAuthorize("@deviceAccessChecker.isOwner(#id, authentication)")
    String revoke(
            @PathVariable("id") UUID id,
            @PathVariable("userId") UUID userId,
            Principal principal,
            RedirectAttributes redirectAttributes) {
        UUID currentUserId = userService.findByEmail(principal.getName()).id();
        try {
            accessManager.revoke(id, userId);
        } catch (LastOwnerRevocationException _) {
            redirectAttributes.addFlashAttribute(ERROR, "Не можна відкликати доступ в останнього власника пристрою");
            return redirectToDevice(id);
        } catch (DeviceAccessNotFoundException _) {
            redirectAttributes.addFlashAttribute(ERROR, "У цього користувача немає доступу до пристрою");
            return redirectToDevice(id);
        }
        if (userId.equals(currentUserId)) {
            redirectAttributes.addFlashAttribute("success", "Ви відкликали власний доступ до пристрою");
            return "redirect:/devices";
        }
        redirectAttributes.addFlashAttribute(SUCCESS, "Доступ відкликано");
        return redirectToDevice(id);
    }

    private Optional<Map<String, Object>> parseArgs(String args) {
        if (!StringUtils.hasText(args)) {
            return Optional.of(Map.of());
        }
        try {
            return Optional.ofNullable(objectMapper.readValue(args, ARGS_TYPE));
        } catch (JacksonException _) {
            return Optional.empty();
        }
    }

    private String describe(InvalidCommandArgsException exception) {
        if (exception.getErrors().isEmpty()) {
            return exception.getMessage();
        }
        return exception.getErrors().entrySet().stream()
                .map(entry -> entry.getKey() + ": " + entry.getValue())
                .collect(Collectors.joining("; "));
    }

    private String redirectToDevice(UUID id) {
        return "redirect:/devices/" + id;
    }
}
