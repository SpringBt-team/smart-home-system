package server.devices.internal;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import server.devices.AccessRole;


@Schema(description = "Дані для надання доступу до пристрою")
record GrantAccessRequest(
        @Schema(description = "Email користувача, якому надається доступ", example = "guest@example.com")
        @NotBlank(message = "Email є обов'язковим")
        String email,

        @Schema(description = "Роль на пристрої: OWNER або GUEST", example = "GUEST")
        @NotNull(message = "Роль є обов'язковою")
        AccessRole role) {
}
