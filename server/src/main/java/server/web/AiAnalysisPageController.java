package server.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import server.ai.AiAnalysisResponse;
import server.ai.ImageAnalysisService;
import server.ai.ImageSignature;
import server.ai.UnsupportedImageFormatException;

import java.io.IOException;

@Controller
class AiAnalysisPageController {

    private static final String VIEW = "devices/analyze";

    private final ImageAnalysisService service;

    AiAnalysisPageController(ImageAnalysisService service) {
        this.service = service;
    }

    @GetMapping("/devices/analyze")
    String form() {
        return VIEW;
    }

    @PostMapping("/devices/analyze")
    String analyze(@RequestParam("file") MultipartFile file, Model model) throws IOException {
        if (file.isEmpty()) {
            model.addAttribute("error", "Оберіть файл із зображенням");
            return VIEW;
        }
        byte[] image = file.getBytes();
        try {
            ImageSignature.requireJpegOrPng(file.getOriginalFilename(), file.getContentType(), image);
            model.addAttribute("result",
                    AiAnalysisResponse.from(service.analyze(file.getOriginalFilename(), file.getContentType(), image)));
        } catch (UnsupportedImageFormatException ex) {
            model.addAttribute("error", ex.getMessage());
        }
        return VIEW;
    }
}
