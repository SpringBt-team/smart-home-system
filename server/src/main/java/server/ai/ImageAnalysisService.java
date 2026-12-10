package server.ai;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ImageAnalysisService {
    AiAnalysisResponse analyze(String fileName, String contentType, byte[] image);
    Page<AiAnalysisResponse> history(Pageable pageable);
}
