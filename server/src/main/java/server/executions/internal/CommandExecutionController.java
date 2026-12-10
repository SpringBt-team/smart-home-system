package server.executions.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import server.openapi.MonitoredEndpoint;
import server.openapi.EventPublishingEndpoint;
import server.openapi.CachedEndpoint;
import server.openapi.AuditedEndpoint;
import server.openapi.BadRequestResponse;
import server.openapi.NotFoundResponse;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import server.executions.CommandExecutionResponse;
import server.executions.CommandExecutionService;
import server.devices.AccessRole;
import server.devices.DeviceService;

import server.users.UserService;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Виконання команд", description = "Запуск команд на пристроях, журнал виконань і зміна статусу")
@RequestMapping("/devices/{deviceId}")
class CommandExecutionController {

    private final CommandExecutionService commandExecutionService;
    private final UserService userService;
    private final DeviceService deviceService;

    CommandExecutionController(CommandExecutionService commandExecutionService, UserService userService,
                               DeviceService deviceService) {
        this.commandExecutionService = commandExecutionService;
        this.userService = userService;
        this.deviceService = deviceService;
    }

    @AuditedEndpoint
    @MonitoredEndpoint
    @CachedEndpoint
    @EventPublishingEndpoint
    @Operation(summary = "Виконати команду", description = "Перевіряє аргументи за схемою команди, виконує її на пристрої та записує результат у журнал.")
    @ApiResponse(responseCode = "200", description = "Команду виконано; у відповіді запис журналу зі статусом SUCCESS або FAILED")
    @BadRequestResponse
    @NotFoundResponse
    @PostMapping("/commands/{commandId}/executions")
    CommandExecutionResponse run(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID deviceId,
            @Parameter(description = "Ідентифікатор команди", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID commandId,
            Principal principal,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Аргументи виконання команди згідно з її схемою") @Valid @RequestBody ExecuteCommandRequest request) {
        return commandExecutionService.execute(deviceId, commandId,
                userService.findByEmail(principal.getName()).id(), request.args());
    }

    @MonitoredEndpoint
    @CachedEndpoint
    @Operation(summary = "Переглянути журнал пристрою", description = "Повертає журнал виконань команд пристрою; власник бачить усі записи (параметр userId їх звужує), гість лише власні.")
    @ApiResponse(responseCode = "200", description = "Журнал виконань")
    @BadRequestResponse
    @NotFoundResponse
    @PreAuthorize("@deviceAccessChecker.hasAccess(#deviceId, authentication)")
    @GetMapping("/executions")
    List<CommandExecutionResponse> journal(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID deviceId,
            Principal principal,
            @Parameter(description = "Показати лише виконання цього користувача (журнал гостя); без нього повертаються всі", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @RequestParam(required = false) UUID userId) {
        UUID currentUserId = userService.findByEmail(principal.getName()).id();
        boolean isOwner = deviceService.findRole(deviceId, currentUserId)
                .filter(role -> role == AccessRole.OWNER)
                .isPresent();
        return commandExecutionService.findJournal(deviceId, isOwner ? userId : currentUserId);
    }

    @Operation(summary = "Отримати виконання за id", description = "Повертає один запис журналу виконань пристрою.")
    @ApiResponse(responseCode = "200", description = "Виконання знайдено")
    @BadRequestResponse
    @NotFoundResponse
    @PreAuthorize("@deviceAccessChecker.hasAccess(#deviceId, authentication)")
    @GetMapping("/executions/{executionId}")
    CommandExecutionResponse getById(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID deviceId,
            @Parameter(description = "Ідентифікатор виконання", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID executionId) {
        return commandExecutionService.findById(deviceId, executionId);
    }

    @AuditedEndpoint
    @CachedEndpoint
    @Operation(summary = "Видалити виконання", description = "Видаляє запис із журналу виконань.")
    @ApiResponse(responseCode = "204", description = "Запис видалено")
    @NotFoundResponse
    @DeleteMapping("/executions/{executionId}")
    ResponseEntity<Void> delete(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID deviceId,
            @Parameter(description = "Ідентифікатор виконання", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID executionId) {
        commandExecutionService.delete(deviceId, executionId);
        return ResponseEntity.noContent().build();
    }
}
