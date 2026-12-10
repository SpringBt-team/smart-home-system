package server.auth.internal;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Результат успішного входу")
public record AuthResponse(
        @Schema(description = "JWT для заголовка Authorization", example = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJvd25lckBleGFtcGxlLmNvbSJ9.signature")
        String accessToken,

        @Schema(description = "Тип токена", example = "Bearer")
        String tokenType,

        @Schema(description = "Строк дії токена в секундах", example = "900")
        long expiresIn
) {
    public static AuthResponse of(String token, long expiresIn) {
        return new AuthResponse(token, "Bearer", expiresIn);
    }
}
