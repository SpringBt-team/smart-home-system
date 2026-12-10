package server.devices.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import server.openapi.MonitoredEndpoint;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import server.devices.DeviceResponse;
import server.devices.DeviceService;
import server.devices.DeviceType;

import server.ApiPaths;
import server.users.UserService;
import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@Tag(name = "Пристрої", description = "Керування розумними пристроями: створення, пошук, перейменування, видалення")
@RequestMapping("/devices")
class DeviceController {

    private final DeviceService deviceService;
    private final UserService userService;

    DeviceController(DeviceService deviceService, UserService userService) {
        this.deviceService = deviceService;
        this.userService = userService;
    }

    @AuditedEndpoint
    @CachedEndpoint
    @Operation(summary = "Створити пристрій", description = "Створює пристрій; автентифікований користувач стає його власником (OWNER).")
    @ApiResponse(responseCode = "201", description = "Пристрій створено; заголовок Location містить адресу ресурсу")
    @BadRequestResponse
    @NotFoundResponse
    @PostMapping
    ResponseEntity<DeviceResponse> create(
            Principal principal,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Назва й тип нового пристрою") @Valid @RequestBody CreateDeviceRequest request) {
        DeviceResponse device = deviceService.create(request.name(), request.type(),
                userService.findByEmail(principal.getName()).id());
        return ResponseEntity.created(URI.create(ApiPaths.PREFIX + "/devices/" + device.id()))
                .body(device);
    }

    @MonitoredEndpoint
    @CachedEndpoint
    @Operation(summary = "Отримати список пристроїв", description = "Повертає пристрої, до яких користувач має доступ, разом із доступами; параметр type фільтрує за типом.")
    @ApiResponse(responseCode = "200", description = "Список пристроїв")
    @BadRequestResponse
    @GetMapping
    List<DeviceResponse> findAll(
            Principal principal,
            @Parameter(description = "Тип пристрою для фільтрації: LAMP, KETTLE, AC, COFFEE_MACHINE або BLINDS; без нього повертаються всі", example = "LAMP") @RequestParam(required = false) DeviceType type) {
        Set<UUID> accessibleIds = deviceService.findAllForUser(userService.findByEmail(principal.getName()).id())
                .stream()
                .map(userDevice -> userDevice.device().id())
                .collect(Collectors.toSet());
        return deviceService.findAll(type).stream()
                .filter(device -> accessibleIds.contains(device.id()))
                .toList();
    }

    @MonitoredEndpoint
    @CachedEndpoint
    @Operation(summary = "Отримати пристрій за id", description = "Повертає пристрій разом зі списком доступів.")
    @ApiResponse(responseCode = "200", description = "Пристрій знайдено")
    @BadRequestResponse
    @NotFoundResponse
    @PreAuthorize("@deviceAccessChecker.hasAccess(#id, authentication)")
    @GetMapping("/{id}")
    DeviceResponse getById(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID id) {
        return deviceService.getWithAccesses(id);
    }

    @AuditedEndpoint
    @CachedEndpoint
    @Operation(summary = "Перейменувати пристрій", description = "Змінює назву пристрою.")
    @ApiResponse(responseCode = "200", description = "Пристрій оновлено")
    @BadRequestResponse
    @NotFoundResponse
    @PutMapping("/{id}")
    DeviceResponse rename(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Нова назва пристрою") @Valid @RequestBody RenameDeviceRequest request) {
        return deviceService.rename(id, request.name());
    }

    @AuditedEndpoint
    @CachedEndpoint
    @Operation(summary = "Видалити пристрій", description = "Видаляє пристрій разом з його доступами, командами та журналом виконань.")
    @ApiResponse(responseCode = "204", description = "Пристрій видалено")
    @NotFoundResponse
    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID id) {
        deviceService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
