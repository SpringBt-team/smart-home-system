package server.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import server.devices.DeviceService;
import server.users.UserService;

import java.security.Principal;
import java.util.UUID;

@Controller
class DeviceListController {

    private final DeviceService deviceService;
    private final UserService userService;

    DeviceListController(DeviceService deviceService, UserService userService) {
        this.deviceService = deviceService;
        this.userService = userService;
    }

    @GetMapping("/")
    String root() {
        return "redirect:/devices";
    }

    @GetMapping("/devices")
    String list(Principal principal, Model model) {
        UUID userId = userService.findByEmail(principal.getName()).id();
        model.addAttribute("devices", deviceService.findAllForUser(userId));
        return "devices/list";
    }
}
