package server.web;

import jakarta.validation.constraints.NotNull;
import server.commands.RequiredRole;

record EditCommandForm(
        @NotNull(message = "Вкажіть схему аргументів") String argsSchema,
        @NotNull(message = "Виберіть роль доступу") RequiredRole requiredRole
) {}
