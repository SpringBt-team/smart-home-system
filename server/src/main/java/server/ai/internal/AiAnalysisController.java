package server.ai.internal;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import server.ai.AiAnalysis;
import server.ai.AiAnalysisResponse;
import server.ai.ImageAnalysisService;
import server.ai.ImageSignature;
import server.openapi.BadRequestResponse;

import java.io.IOException;

@RestController
@Tag(name = "AI-аналіз", description = "Аналіз фото пристрою для реєстрації та історія аналізів")
@RequestMapping("/ai/analyses")
class AiAnalysisController {

    private final ImageAnalysisService service;

    AiAnalysisController(ImageAnalysisService service) {
        this.service = service;
    }

    @Operation(summary = "Проаналізувати фото пристрою", description = "Приймає JPEG або PNG, визначає тип пристрою і пропонує назву, зберігає результат в історії. Якщо модель недоступна, зберігається резервне значення з fallback = true.")
    @ApiResponse(responseCode = "201", description = "Аналіз виконано і збережено")
    @BadRequestResponse
    @ApiResponse(responseCode = "415", description = "Файл не є зображенням JPEG або PNG",
            content = @Content(mediaType = "application/problem+json",
                    schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<AiAnalysisResponse> upload(@RequestParam("file") MultipartFile file) throws IOException {
        byte[] image = file.getBytes();
        validate(file, image);
        AiAnalysis saved = service.analyze(file.getOriginalFilename(), file.getContentType(), image);
        return ResponseEntity.status(HttpStatus.CREATED).body(AiAnalysisResponse.from(saved));
    }

    @Operation(summary = "Отримати історію аналізів", description = "Повертає аналізи сторінками, нові першими; параметри page і size.")
    @ApiResponse(responseCode = "200", description = "Сторінка історії аналізів")
    @BadRequestResponse
    @GetMapping
    PagedModel<AiAnalysisResponse> history(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return new PagedModel<>(service.history(pageable).map(AiAnalysisResponse::from));
    }

    private void validate(MultipartFile file, byte[] image) {
        if (file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Файл порожній");
        }
        ImageSignature.requireJpegOrPng(file.getOriginalFilename(), file.getContentType(), image);
    }
}
