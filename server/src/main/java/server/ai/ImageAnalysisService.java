package server.ai;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ImageAnalysisService {
    AiAnalysis analyze(String fileName, String contentType, byte[] image);
    Page<AiAnalysis> history(Pageable pageable);
}
