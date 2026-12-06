package server.support;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.List;

public class StubChatModel implements ChatModel {

    private static final String DEFAULT_RESPONSE = """
            {"deviceType":"LAMP","suggestedName":"Настільна лампа","summary":"Зображено настільну лампу."}
            """;

    private volatile String responseJson = DEFAULT_RESPONSE;
    private volatile RuntimeException failure;

    @Override
    public ChatResponse call(Prompt prompt) {
        RuntimeException currentFailure = failure;
        if (currentFailure != null) {
            throw currentFailure;
        }
        return new ChatResponse(List.of(new Generation(new AssistantMessage(responseJson))));
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return Flux.just(call(prompt));
    }

    public void setResponseJson(String responseJson) {
        this.responseJson = responseJson;
        this.failure = null;
    }

    public void setFailure(RuntimeException failure) {
        this.failure = failure;
    }

    public void reset() {
        this.responseJson = DEFAULT_RESPONSE;
        this.failure = null;
    }
}
