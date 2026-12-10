package server.devices.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import server.openapi.OwnerOnlyEndpoint;
import server.openapi.EventPublishingEndpoint;
import server.openapi.CachedEndpoint;
import server.openapi.AuditedEndpoint;
import server.openapi.BadRequestResponse;
import server.openapi.ConflictResponse;
import server.openapi.NotFoundResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import server.devices.DeviceAccessResponse;
import server.users.UserService;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Доступи до пристроїв", description = "Надання, відкликання та перегляд доступів користувачів до пристроїв")
class DeviceAccessController {

    private final DeviceAccessService accessService;
    private final UserService userService;

    DeviceAccessController(DeviceAccessService accessService, UserService userService) {
        this.accessService = accessService;
        this.userService = userService;
    }

    @AuditedEndpoint
    @CachedEndpoint
    @OwnerOnlyEndpoint
    @EventPublishingEndpoint
    @Operation(summary = "Надати доступ до пристрою", description = "Надає користувачеві (за email) роль OWNER або GUEST на пристрої; той, хто надає доступ, визначається за токеном.")
    @ApiResponse(responseCode = "201", description = "Доступ надано")
    @BadRequestResponse
    @NotFoundResponse
    @ConflictResponse
    @PostMapping("/devices/{id}/accesses")
    ResponseEntity<DeviceAccessResponse> grant(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Email користувача та роль") @Valid @RequestBody GrantAccessRequest request,
            Principal principal) {
        DeviceAccessResponse access = accessService.grant(
                id,
                request.email(),
                request.role(),
                userService.findByEmail(principal.getName()).id()
        );
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(access);
    }

    @AuditedEndpoint
    @CachedEndpoint
    @OwnerOnlyEndpoint
    @Operation(summary = "Відкликати доступ", description = "Прибирає доступ користувача до пристрою. Доступ останнього власника відкликати не можна.")
    @ApiResponse(responseCode = "204", description = "Доступ відкликано")
    @ConflictResponse
    @NotFoundResponse
    @DeleteMapping("/devices/{id}/accesses/{userId}")
    ResponseEntity<Void> revoke(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID id,
            @Parameter(description = "Ідентифікатор користувача, якому відкликається доступ", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID userId) {
        accessService.revoke(id, userId);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Переглянути доступи пристрою", description = "Повертає всіх користувачів, які мають доступ до пристрою, з їхніми ролями.")
    @ApiResponse(responseCode = "200", description = "Список доступів")
    @NotFoundResponse
    @PreAuthorize("@deviceAccessChecker.hasAccess(#id, authentication)")
    @GetMapping("/devices/{id}/accesses")
    ResponseEntity<List<DeviceAccessResponse>> findByDevice(
            @Parameter(description = "Ідентифікатор пристрою", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID id) {
        return ResponseEntity.ok(accessService.findByDevice(id));
    }

    @Operation(summary = "Переглянути пристрої користувача", description = "Повертає доступи користувача разом з пристроями, до яких він має доступ; доступний лише самому користувачу.")
    @ApiResponse(responseCode = "200", description = "Список доступів користувача")
    @PreAuthorize("authentication.principal.id == #userId")
    @GetMapping("/users/{userId}/devices")
    ResponseEntity<List<DeviceAccessResponse>> findByUser(
            @Parameter(description = "Ідентифікатор користувача", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID userId) {
        return ResponseEntity.ok(accessService.findByUser(userId));
    }
}