package server.ai.internal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeTypeUtils;
import server.ai.AiAnalysis;
import server.ai.AiAnalysisRepository;
import server.ai.AiAnalysisResponse;
import server.ai.ImageAnalysisResult;
import server.ai.ImageAnalysisService;
import server.devices.DeviceType;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;

@Service
class ImageAnalysisServiceImpl implements ImageAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(ImageAnalysisServiceImpl.class);
    private static final String UNKNOWN = "UNKNOWN";
    private static final ImageAnalysisResult FALLBACK =
            new ImageAnalysisResult(UNKNOWN, "Невідомий пристрій", "Автоматичний аналіз недоступний");

    private final ChatClient chatClient;
    private final AiAnalysisRepository repository;
    private final Clock clock;

    ImageAnalysisServiceImpl(ChatClient chatClient, AiAnalysisRepository repository, Clock clock) {
        this.chatClient = chatClient;
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public AiAnalysisResponse analyze(String fileName, String contentType, byte[] image) {
        long start = System.nanoTime();
        ImageAnalysisResult result;
        boolean fallback = false;
        try {
            result = chatClient.prompt()
                    .user(user -> user
                            .text("Проаналізуйте це фото пристрою розумного дому.")
                            .media(MimeTypeUtils.parseMimeType(contentType), new ByteArrayResource(image)))
                    .call()
                    .entity(ImageAnalysisResult.class);
            if (result == null) {
                result = FALLBACK;
                fallback = true;
            }
        } catch (RuntimeException e) {
            log.warn("Аналіз зображення {} не вдався, збережено резервне значення", fileName, e);
            result = FALLBACK;
            fallback = true;
        }
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        return AiAnalysisResponse.from(repository.save(new AiAnalysis(fileName, contentType,
                new ImageAnalysisResult(knownDeviceType(result.deviceType()), result.suggestedName(), result.summary()),
                fallback, elapsedMs, Instant.now(clock))));
    }

    @Override
    public Page<AiAnalysisResponse> history(Pageable pageable) {
        return repository.findAll(pageable).map(AiAnalysisResponse::from);
    }

    private static String knownDeviceType(String deviceType) {
        boolean known = Arrays.stream(DeviceType.values())
                .anyMatch(type -> type.name().equals(deviceType));
        return known ? deviceType : UNKNOWN;
    }
}
