package server.openapi;

public final class ApiTags {

    public static final String AUDIT = "Аудит (AOP)";
    public static final String MONITORING = "Моніторинг (метрики)";
    public static final String CACHING = "Кешування";
    public static final String EVENTS = "Події (Modulith)";
    public static final String OWNER_ONLY = "Лише власник (@PreAuthorize)";

    private ApiTags() {
    }
}
