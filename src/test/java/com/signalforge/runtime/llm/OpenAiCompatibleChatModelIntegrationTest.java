package com.signalforge.runtime.llm;

import com.signalforge.runtime.tools.ToolRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "signalforge.llm.provider=openai-compatible",
        "signalforge.llm.base-url=${SIGNALFORGE_LLM_BASE_URL:https://api.openai.com/v1}",
        "signalforge.llm.api-key=${SIGNALFORGE_LLM_API_KEY:}",
        "signalforge.llm.model=${SIGNALFORGE_LLM_MODEL:gpt-4o-mini}"
})
@EnabledIfEnvironmentVariable(named = "SIGNALFORGE_LLM_API_KEY", matches = ".+")
class OpenAiCompatibleChatModelIntegrationTest {

    @Autowired
    private ChatModelFactory modelFactory;

    @Autowired
    private ToolRegistry toolRegistry;

    @Test
    void completesWithToolDefinitionsAndParsesToolCallsOrContent() {
        ChatModel model = modelFactory.create(null);

        ChatModelRequest request = new ChatModelRequest(
                "You are assisting with a task. If it helps, call the 'document' tool to "
                        + "normalize this text: 'Hello,    OpenAI!'. "
                        + "Otherwise, answer directly.",
                toolRegistry.descriptors());

        ChatModelResponse response = model.complete(request);

        assertThat(response).isNotNull();
        if (response.requestsTool()) {
            assertThat(response.toolCall()).isNotNull();
            assertThat(response.toolCall().name()).isNotBlank();
        } else {
            assertThat(response.content()).isNotBlank();
        }
    }
}
