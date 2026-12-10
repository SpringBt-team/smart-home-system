package server.users.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import server.openapi.AuditedEndpoint;
import server.openapi.BadRequestResponse;
import server.openapi.ConflictResponse;
import server.openapi.NotFoundResponse;
import server.openapi.PublicEndpoint;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import server.users.UserAccount;
import server.users.UserService;
import server.ApiPaths;
import java.net.URI;
import java.util.UUID;

@RestController
@Tag(name = "Користувачі", description = "Реєстрація та перегляд власного профілю; керування користувачами доступне адміністратору через /actuator/users")
@RequestMapping("/users")
class UserController {

    private final UserService userService;

    UserController(UserService userService) {
        this.userService = userService;
    }

    @AuditedEndpoint
    @Operation(summary = "Зареєструвати користувача", description = "Створює нового користувача. Email має бути унікальним.")
    @ApiResponse(responseCode = "201", description = "Користувача створено")
    @BadRequestResponse
    @ConflictResponse
    @PublicEndpoint
    @PostMapping
    ResponseEntity<UserResponse> register(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Дані для реєстрації нового користувача") @Valid @RequestBody CreateUserRequest request) {
        UserAccount account = userService.register(request.email(), request.password(), request.name());
        return ResponseEntity.created(URI.create(ApiPaths.PREFIX + "/users/" + account.id()))
                .body(UserResponse.from(account));
    }

    @Operation(summary = "Отримати власний профіль", description = "Повертає профіль користувача; доступний лише самому користувачу.")
    @ApiResponse(responseCode = "200", description = "Користувача знайдено")
    @BadRequestResponse
    @NotFoundResponse
    @PreAuthorize("authentication.principal.id == #id")
    @GetMapping("/{id}")
    ResponseEntity<UserResponse> getById(
            @Parameter(description = "Ідентифікатор користувача", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6") @PathVariable UUID id) {
        UserAccount account = userService.findById(id);
        return ResponseEntity.ok(UserResponse.from(account));
    }
}
