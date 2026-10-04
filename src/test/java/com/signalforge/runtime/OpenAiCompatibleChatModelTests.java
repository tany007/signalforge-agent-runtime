package com.signalforge.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.signalforge.runtime.llm.ChatMessage;
import com.signalforge.runtime.llm.ChatModelRequest;
import com.signalforge.runtime.llm.ChatModelResponse;
import com.signalforge.runtime.llm.impl.OpenAiCompatibleChatModel;
import com.signalforge.runtime.tools.ToolDescriptor;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.containsString;

class OpenAiCompatibleChatModelTests {

    @Test
    void translatesToolCallsAndContinuesWithProviderMessages() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenAiCompatibleChatModel model = new OpenAiCompatibleChatModel(
                builder, new ObjectMapper(), "https://provider.test/v1", "test-key", "test-model");

        server.expect(requestTo("https://provider.test/v1/chat/completions"))
                .andExpect(content().string(containsString("\"tools\"")))
                .andRespond(withSuccess("""
                        {
                          "choices": [{
                            "message": {
                              "role": "assistant",
                              "tool_calls": [{
                                "id": "call_123",
                                "type": "function",
                                "function": {
                                  "name": "document",
                                  "arguments": "{\\"content\\":\\"SignalForge architecture\\"}"
                                }
                              }]
                            }
                          }]
                        }
                        """, MediaType.APPLICATION_JSON));

        server.expect(requestTo("https://provider.test/v1/chat/completions"))
                .andExpect(content().string(containsString("\"tool_call_id\":\"call_123\"")))
                .andExpect(content().string(containsString("\"role\":\"assistant\"")))
                .andRespond(withSuccess("""
                        {
                          "choices": [{
                            "message": {
                              "role": "assistant",
                              "content": "The architecture evidence is ready."
                            }
                          }]
                        }
                        """, MediaType.APPLICATION_JSON));

        ChatModelResponse toolResponse = model.complete(new ChatModelRequest(
                "Find architecture evidence", List.of(new ToolDescriptor("document", "Reads documents"))));

        assertThat(toolResponse.requestsTool()).isTrue();
        assertThat(toolResponse.toolCall().id()).isEqualTo("call_123");
        assertThat(toolResponse.toolCall().name()).isEqualTo("document");
        assertThat(toolResponse.toolCall().arguments())
                .containsEntry("content", "SignalForge architecture");

        ChatModelResponse finalResponse = model.complete(new ChatModelRequest(List.of(
                ChatMessage.user("Find architecture evidence"),
                ChatMessage.assistantToolCall(toolResponse.toolCall()),
                ChatMessage.toolResult("call_123", "COMPLETED: SignalForge architecture")), List.of()));

        assertThat(finalResponse.content()).isEqualTo("The architecture evidence is ready.");
        server.verify();
    }
}
