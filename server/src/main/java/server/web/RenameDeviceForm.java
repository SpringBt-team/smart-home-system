package server.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

record RenameDeviceForm(
        @NotBlank(message = "Вкажіть назву пристрою")
        @Size(max = 255, message = "Назва не може бути довшою за 255 символів") String name
) {}
