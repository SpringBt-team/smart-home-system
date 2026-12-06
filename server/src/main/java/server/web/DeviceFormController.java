package server.web;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import server.devices.DeviceResponse;
import server.devices.DeviceService;
import server.devices.DeviceType;
import server.users.UserService;

import java.security.Principal;
import java.util.Arrays;
import java.util.UUID;

@Controller
class DeviceFormController {

    private final DeviceService deviceService;
    private final UserService userService;

    DeviceFormController(DeviceService deviceService, UserService userService) {
        this.deviceService = deviceService;
        this.userService = userService;
    }

    @GetMapping("/devices/new")
    String form(@RequestParam(required = false) String name,
                @RequestParam(required = false) String type,
                Model model) {
        DeviceType suggestedType = Arrays.stream(DeviceType.values())
                .filter(candidate -> candidate.name().equals(type))
                .findFirst()
                .orElse(null);
        model.addAttribute("form", new CreateDeviceForm(name, suggestedType));
        model.addAttribute("types", DeviceType.values());
        return "devices/new";
    }

    @PostMapping("/devices")
    String create(Principal principal,
                  @Valid @ModelAttribute("form") CreateDeviceForm form,
                  BindingResult bindingResult,
                  Model model,
                  RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("types", DeviceType.values());
            return "devices/new";
        }
        UUID userId = userService.findByEmail(principal.getName()).id();
        DeviceResponse device = deviceService.create(form.name().strip(), form.type(), userId);
        redirectAttributes.addFlashAttribute("success", "Пристрій «" + device.name() + "» додано");
        return "redirect:/devices";
    }
}
