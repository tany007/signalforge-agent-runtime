package com.signalforge.runtime;


import com.fasterxml.jackson.databind.ObjectMapper;
import com.signalforge.runtime.llm.ChatMessage;
import com.signalforge.runtime.llm.ChatModelRequest;
import com.signalforge.runtime.llm.ChatModelResponse;
import com.signalforge.runtime.llm.ToolChoice;
import com.signalforge.runtime.llm.impl.OpenAiCompatibleChatModel;
import com.signalforge.runtime.tools.ToolDescriptor;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("live-provider")
class LiveOpenAiCompatibleChatModelIT {

    @Test
    void returnsFinalAnswerFromConfiguredProvider() {
        assumeProviderConfigured();

        ChatModelResponse response = model().complete(new ChatModelRequest(
                "Reply with a concise acknowledgement that SignalForge is an orchestration runtime.",
                List.of()));

        assertThat(response.requestsTool()).isFalse();
        assertThat(response.content()).isNotBlank();
    }

    @Test
    void returnsRequiredDocumentToolCallFromConfiguredProvider() {
        assumeProviderConfigured();

        ChatModelResponse response = model().complete(new ChatModelRequest(
                List.of(ChatMessage.user(
                        "Call the document tool with content set to 'SignalForge evidence'.")),
                List.of(new ToolDescriptor("document", "Extract normalized text from a document.")),
                ToolChoice.REQUIRED));

        assertThat(response.requestsTool()).isTrue();
        assertThat(response.toolCall().id()).isNotBlank();
        assertThat(response.toolCall().name()).isEqualTo("document");
    }

    private OpenAiCompatibleChatModel model() {
        return new OpenAiCompatibleChatModel(
                RestClient.builder(),
                new ObjectMapper(),
                environment("SIGNALFORGE_LLM_BASE_URL", "https://api.openai.com/v1"),
                System.getenv("SIGNALFORGE_LLM_API_KEY"),
                environment("SIGNALFORGE_LLM_MODEL", "gpt-4o-mini"));
    }

    private void assumeProviderConfigured() {
        Assumptions.assumeTrue(
                System.getenv("SIGNALFORGE_LLM_API_KEY") != null
                        && !System.getenv("SIGNALFORGE_LLM_API_KEY").isBlank(),
                "SIGNALFORGE_LLM_API_KEY is required for live provider tests");
    }

    private String environment(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}
