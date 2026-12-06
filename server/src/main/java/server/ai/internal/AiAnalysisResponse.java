package server.ai.internal;

import io.swagger.v3.oas.annotations.media.Schema;
import server.ai.AiAnalysis;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Результат AI-аналізу фото пристрою")
record AiAnalysisResponse(
        @Schema(description = "Ідентифікатор аналізу", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
        UUID id,

        @Schema(description = "Назва завантаженого файлу", example = "photo.jpg")
        String fileName,

        @Schema(description = "Тип вмісту файлу", example = "image/jpeg")
        String contentType,

        @Schema(description = "Тип пристрою, визначений за фото; UNKNOWN, якщо визначити не вдалося", example = "LAMP")
        String deviceType,

        @Schema(description = "Запропонована назва пристрою", example = "Настільна лампа")
        String suggestedName,

        @Schema(description = "Короткий опис фото", example = "На фото настільна лампа з білим абажуром")
        String summary,

        @Schema(description = "true, якщо модель недоступна і збережено резервне значення", example = "false")
        boolean fallback,

        @Schema(description = "Тривалість аналізу в мілісекундах", example = "1250")
        long processingTimeMs,

        @Schema(description = "Момент аналізу (UTC)", example = "2026-12-02T12:00:00Z")
        Instant createdAt) {
    static AiAnalysisResponse from(AiAnalysis analysis) {
        return new AiAnalysisResponse(analysis.getId(), analysis.getFileName(), analysis.getContentType(),
                analysis.getDeviceType(), analysis.getSuggestedName(), analysis.getSummary(),
                analysis.isFallback(), analysis.getProcessingTimeMs(), analysis.getCreatedAt());
    }
}
