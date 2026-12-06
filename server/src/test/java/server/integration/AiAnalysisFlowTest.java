package server.integration;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import server.support.IntegrationTest;
import server.support.SeedData;
import server.support.StubChatModel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class AiAnalysisFlowTest {

    private static final String ANALYSES_URL = "/api/ai/analyses";
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4E, 0x47};

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private StubChatModel stub;

    @BeforeEach
    void resetStub() {
        stub.reset();
    }

    @Test
    void upload_ShouldSaveAnalysisRow() throws Exception {
        stub.setResponseJson("""
                {"deviceType":"LAMP","suggestedName":"Настільна лампа","summary":"Лампа з білим абажуром."}
                """);

        mockMvc.perform(multipart(ANALYSES_URL)
                        .file(pngFile())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fileName").value("lamp.png"))
                .andExpect(jsonPath("$.contentType").value("image/png"))
                .andExpect(jsonPath("$.deviceType").value("LAMP"))
                .andExpect(jsonPath("$.suggestedName").value("Настільна лампа"))
                .andExpect(jsonPath("$.fallback").value(false))
                .andExpect(jsonPath("$.processingTimeMs").value(greaterThanOrEqualTo(0)));

        assertThat(analysisCount()).isEqualTo(1);
        assertThat(jdbc.sql("select file_name from ai_analyses").query(String.class).single())
                .isEqualTo("lamp.png");
        assertThat(jdbc.sql("select content_type from ai_analyses").query(String.class).single())
                .isEqualTo("image/png");
        assertThat(jdbc.sql("select device_type from ai_analyses").query(String.class).single())
                .isEqualTo("LAMP");
        assertThat(jdbc.sql("select suggested_name from ai_analyses").query(String.class).single())
                .isEqualTo("Настільна лампа");
        assertThat(jdbc.sql("select fallback from ai_analyses").query(Boolean.class).single()).isFalse();
        assertThat(jdbc.sql("select processing_time_ms from ai_analyses").query(Long.class).single())
                .isGreaterThanOrEqualTo(0L);
    }

    @Test
    void upload_WhenModelFails_ShouldSaveFallback() throws Exception {
        stub.setFailure(new IllegalStateException("stub model failure"));

        MvcResult result = mockMvc.perform(multipart(ANALYSES_URL)
                        .file(pngFile())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.deviceType").value("UNKNOWN"))
                .andExpect(jsonPath("$.fallback").value(true))
                .andExpect(content().string(not(containsString("stub model failure"))))
                .andReturn();

        assertThat(result.getResponse().getContentAsString()).doesNotContain("stub model failure");
        assertThat(analysisCount()).isEqualTo(1);
        assertThat(jdbc.sql("select device_type from ai_analyses").query(String.class).single())
                .isEqualTo("UNKNOWN");
        assertThat(jdbc.sql("select fallback from ai_analyses").query(Boolean.class).single()).isTrue();
    }

    @Test
    void upload_WhenUnknownDeviceType_ShouldStoreUnknown() throws Exception {
        stub.setResponseJson("""
                {"deviceType":"TOASTER","suggestedName":"Тостер","summary":"На фото тостер."}
                """);

        mockMvc.perform(multipart(ANALYSES_URL)
                        .file(pngFile())
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.deviceType").value("UNKNOWN"))
                .andExpect(jsonPath("$.fallback").value(false));

        assertThat(jdbc.sql("select device_type from ai_analyses").query(String.class).single())
                .isEqualTo("UNKNOWN");
        assertThat(jdbc.sql("select fallback from ai_analyses").query(Boolean.class).single()).isFalse();
    }

    @Test
    void upload_WhenUnsupportedFormat_ShouldReturn415() throws Exception {
        mockMvc.perform(multipart(ANALYSES_URL)
                        .file(new MockMultipartFile("file", "notes.txt", "text/plain", "plain text".getBytes()))
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isUnsupportedMediaType());

        assertThat(analysisCount()).isZero();

        mockMvc.perform(multipart(ANALYSES_URL)
                        .file(new MockMultipartFile("file", "empty.png", "image/png", new byte[0]))
                        .header(HttpHeaders.AUTHORIZATION, bearerToken()))
                .andExpect(status().isBadRequest());

        assertThat(analysisCount()).isZero();
    }

    @Test
    void history_ShouldPaginate() throws Exception {
        String token = bearerToken();
        upload(token);
        upload(token);
        upload(token);

        mockMvc.perform(get(ANALYSES_URL)
                        .queryParam("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(3));

        mockMvc.perform(get(ANALYSES_URL)
                        .queryParam("page", "1")
                        .queryParam("size", "2")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(3));

        assertThat(analysisCount()).isEqualTo(3);
    }

    @Test
    void upload_WithoutToken_ShouldReturn401() throws Exception {
        mockMvc.perform(multipart(ANALYSES_URL).file(pngFile()))
                .andExpect(status().isUnauthorized());

        assertThat(analysisCount()).isZero();
    }

    private void upload(String token) throws Exception {
        mockMvc.perform(multipart(ANALYSES_URL)
                        .file(pngFile())
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isCreated());
    }

    private MockMultipartFile pngFile() {
        return new MockMultipartFile("file", "lamp.png", MediaType.IMAGE_PNG_VALUE, PNG_SIGNATURE);
    }

    private String bearerToken() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + SeedData.OWNER_EMAIL + "\",\"password\":\""
                                + SeedData.PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return "Bearer " + JsonPath.read(
                result.getResponse().getContentAsString(), "$.accessToken");
    }

    private int analysisCount() {
        return jdbc.sql("select count(*) from ai_analyses").query(Integer.class).single();
    }
}
