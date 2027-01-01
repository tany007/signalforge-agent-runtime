package com.signalforge.runtime.llm;

import com.sun.net.httpserver.HttpServer;
import com.signalforge.runtime.tools.ToolRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "signalforge.llm.provider=openai-compatible",
        "signalforge.llm.model=gpt-4o-mini"
})
@ActiveProfiles("test")
class OpenAiCompatibleChatModelIntegrationTest {

    private static final String TOOL_CALL_RESPONSE = """
            {
              "model": "gpt-4o-mini",
              "usage": {"prompt_tokens": 10, "completion_tokens": 5},
              "choices": [{
                "index": 0,
                "finish_reason": "tool_calls",
                "message": {
                  "role": "assistant",
                  "content": null,
                  "tool_calls": [{
                    "id": "call_test_1",
                    "type": "function",
                    "function": {"name": "document", "arguments": "{\\"content\\":\\"Hello, OpenAI!\\"}"}
                  }]
                }
              }]
            }
            """;

    private static HttpServer fakeProvider;
    private static volatile String lastRequestBody = "";

    @Autowired
    private ChatModelFactory modelFactory;

    @Autowired
    private ToolRegistry toolRegistry;

    @BeforeAll
    static void startFakeProvider() throws IOException {
        fakeProvider = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        fakeProvider.createContext("/v1/chat/completions", exchange -> {
            lastRequestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] body = TOOL_CALL_RESPONSE.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        fakeProvider.start();
    }

    @AfterAll
    static void stopFakeProvider() {
        if (fakeProvider != null) {
            fakeProvider.stop(0);
        }
    }

    @DynamicPropertySource
    static void providerProperties(DynamicPropertyRegistry registry) {
        registry.add("signalforge.llm.base-url",
                () -> "http://localhost:" + fakeProvider.getAddress().getPort() + "/v1");
        registry.add("signalforge.llm.api-key", () -> "test-api-key");
    }

    @Test
    void sendsToolDefinitionsAndParsesToolCallFromResponse() {
        ChatModel model = modelFactory.create(null);

        ChatModelRequest request = new ChatModelRequest(
                "You are assisting with a task. If it helps, call the 'document' tool to "
                        + "normalize this text: 'Hello,    OpenAI!'. "
                        + "Otherwise, answer directly.",
                toolRegistry.descriptors());

        ChatModelResponse response = model.complete(request);

        assertThat(lastRequestBody).contains("\"tools\"").contains("\"document\"");
        assertThat(response.requestsTool()).isTrue();
        assertThat(response.toolCall().id()).isEqualTo("call_test_1");
        assertThat(response.toolCall().name()).isEqualTo("document");
        assertThat(response.toolCall().arguments()).containsEntry("content", "Hello, OpenAI!");
    }
}
