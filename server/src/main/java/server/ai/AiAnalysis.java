package server.ai;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "ai_analyses")
public class AiAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String fileName;

    @Column(nullable = false, length = 100)
    private String contentType;

    @Column(nullable = false, length = 30)
    private String deviceType;

    @Column(length = 100)
    private String suggestedName;

    @Column(length = 2000)
    private String summary;

    @Column(nullable = false)
    private boolean fallback;

    @Column(nullable = false)
    private long processingTimeMs;

    @Column(nullable = false)
    private Instant createdAt;

    protected AiAnalysis() {
    }

    public AiAnalysis(String fileName, String contentType, ImageAnalysisResult result,
                      boolean fallback, long processingTimeMs, Instant createdAt) {
        this.fileName = fileName;
        this.contentType = contentType;
        this.deviceType = result.deviceType();
        this.suggestedName = result.suggestedName();
        this.summary = result.summary();
        this.fallback = fallback;
        this.processingTimeMs = processingTimeMs;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getFileName() {
        return fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public String getSuggestedName() {
        return suggestedName;
    }

    public String getSummary() {
        return summary;
    }

    public boolean isFallback() {
        return fallback;
    }

    public long getProcessingTimeMs() {
        return processingTimeMs;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
