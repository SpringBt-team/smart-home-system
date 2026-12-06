package server.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import server.support.IntegrationTest;
import server.support.SeedData;
import server.support.StubChatModel;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
class AiAnalysisPageTest {

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A};

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StubChatModel stub;

    @BeforeEach
    void resetStub() {
        stub.reset();
    }

    @Test
    void anonymousUserIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/devices/analyze"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void formShowsFileInput() throws Exception {
        mockMvc.perform(get("/devices/analyze").with(user(SeedData.OWNER_EMAIL)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("name=\"file\"")))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void uploadShowsAnalysisResult() throws Exception {
        stub.setResponseJson("""
                {"deviceType":"KETTLE","suggestedName":"Електрочайник","summary":"Чайник із пластиковою ручкою."}
                """);

        mockMvc.perform(multipart("/devices/analyze")
                        .file(new MockMultipartFile("file", "kettle.png", "image/png", PNG_SIGNATURE))
                        .with(user(SeedData.OWNER_EMAIL))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("KETTLE")))
                .andExpect(content().string(containsString("Електрочайник")))
                .andExpect(content().string(containsString("/devices/new?name=")))
                .andExpect(content().string(not(containsString("Автоматичний аналіз недоступний"))));
    }

    @Test
    void uploadShowsFallbackNoticeWhenModelFails() throws Exception {
        stub.setFailure(new IllegalStateException("model is down"));

        mockMvc.perform(multipart("/devices/analyze")
                        .file(new MockMultipartFile("file", "lamp.png", "image/png", PNG_SIGNATURE))
                        .with(user(SeedData.OWNER_EMAIL))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Автоматичний аналіз недоступний")))
                .andExpect(content().string(containsString("UNKNOWN")))
                .andExpect(content().string(not(containsString("/devices/new?name="))));
    }

    @Test
    void uploadOfNonImageShowsError() throws Exception {
        mockMvc.perform(multipart("/devices/analyze")
                        .file(new MockMultipartFile("file", "notes.txt", "text/plain", "hello".getBytes()))
                        .with(user(SeedData.OWNER_EMAIL))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("не є зображенням JPEG або PNG")));
    }

    @Test
    void uploadOfEmptyFileShowsError() throws Exception {
        mockMvc.perform(multipart("/devices/analyze")
                        .file(new MockMultipartFile("file", "empty.png", "image/png", new byte[0]))
                        .with(user(SeedData.OWNER_EMAIL))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Оберіть файл із зображенням")));
    }
}
