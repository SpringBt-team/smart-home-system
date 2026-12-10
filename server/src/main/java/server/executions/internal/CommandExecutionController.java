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
import server.openapi.UnprocessableResponse;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import server.executions.CommandExecutionResponse;
import server.executions.CommandExecutionService;

import server.ApiPaths;
import server.users.UserService;
import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Виконання команд", description = "Запуск команд на пристроях, журнал виконань і зміна статусу")
@RequestMapping("/devices/{deviceId}")
class CommandExecutionController {

    private final CommandExecutionService commandExecutionService;
    private final UserService userService;

    CommandExecutionController(CommandExecutionService commandExecutionService, UserService userService) {
        this.commandExecutionService = commandExecutionService;
        this.userService = userService;
    }

    @AuditedEndpoint
    @MonitoredEndpoint
    @CachedEndpoint
    @EventPublishingEndpoint
    @Operation(summary = "Виконати команду", description = "Перевіряє аргументи за схемою команди, виконує її на пристрої та записує результат у журнал.")
    @ApiResponse(responseCode = "202", description = "Команду прийнято до виконання; заголовок Location містить адресу виконання")
    @BadRequestResponse
    @NotFoundResponse
    @PostMapping("/commands/{commandId}/executions")
    ResponseEntity<CommandExecutionResponse> run(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID deviceId,
            @Parameter(description = "Ідентифікатор команди", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID commandId,
            Principal principal,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Аргументи виконання команди згідно з її схемою") @Valid @RequestBody ExecuteCommandRequest request) {
        CommandExecutionResponse execution = commandExecutionService.execute(deviceId, commandId,
                userService.findByEmail(principal.getName()).id(), request.args());
        URI location = URI.create(ApiPaths.PREFIX + "/devices/" + deviceId + "/executions/" + execution.id());
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .location(location)
                .body(execution);
    }

    @MonitoredEndpoint
    @CachedEndpoint
    @Operation(summary = "Переглянути журнал пристрою", description = "Повертає журнал виконань команд пристрою; параметр userId залишає лише записи цього користувача (журнал гостя).")
    @ApiResponse(responseCode = "200", description = "Журнал виконань")
    @BadRequestResponse
    @NotFoundResponse
    @GetMapping("/executions")
    List<CommandExecutionResponse> journal(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID deviceId,
            @Parameter(description = "Показати лише виконання цього користувача (журнал гостя); без нього повертаються всі", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @RequestParam(required = false) UUID userId) {
        return commandExecutionService.findJournal(deviceId, userId);
    }

    @Operation(summary = "Отримати виконання за id", description = "Повертає один запис журналу виконань пристрою.")
    @ApiResponse(responseCode = "200", description = "Виконання знайдено")
    @BadRequestResponse
    @NotFoundResponse
    @GetMapping("/executions/{executionId}")
    CommandExecutionResponse getById(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID deviceId,
            @Parameter(description = "Ідентифікатор виконання", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID executionId) {
        return commandExecutionService.findById(deviceId, executionId);
    }

    @AuditedEndpoint
    @CachedEndpoint
    @Operation(summary = "Змінити статус виконання", description = "Переводить виконання в новий статус за допустимими переходами (PENDING, RUNNING, SUCCESS, FAILED, TIMEOUT).")
    @ApiResponse(responseCode = "200", description = "Статус змінено")
    @BadRequestResponse
    @NotFoundResponse
    @UnprocessableResponse
    @PatchMapping("/executions/{executionId}")
    CommandExecutionResponse changeStatus(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID deviceId,
            @Parameter(description = "Ідентифікатор виконання", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID executionId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Новий статус виконання") @Valid @RequestBody ChangeStatusRequest request) {
        return commandExecutionService.changeStatus(deviceId, executionId, request.status());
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
