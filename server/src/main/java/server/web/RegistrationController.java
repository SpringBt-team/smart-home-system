package server.web;

import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import server.users.EmailAlreadyRegisteredException;
import server.users.UserService;

@Controller
class RegistrationController {

    private static final String FORM = "form";
    private static final String REGISTER_VIEW = "register";

    private final UserService userService;

    RegistrationController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/register")
    String page(Model model) {
        model.addAttribute(FORM, RegisterForm.empty());
        return REGISTER_VIEW;
    }

    @PostMapping("/register")
    String register(@Valid @ModelAttribute(FORM) RegisterForm form, BindingResult bindingResult) {
        if (bindingResult.hasErrors()) {
            return REGISTER_VIEW;
        }
        try {
            userService.register(form.email().strip(), form.password(), form.name().strip());
        } catch (EmailAlreadyRegisteredException _) {
            bindingResult.rejectValue("email", "email.duplicate", "Користувач з таким email уже існує");
            return REGISTER_VIEW;
        }
        return "redirect:/login?registered";
    }
}
