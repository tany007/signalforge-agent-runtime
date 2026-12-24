package com.signalforge.runtime;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.execution.AgentToolLoopService;
import com.signalforge.runtime.llm.ChatModelResponse;
import com.signalforge.runtime.llm.ChatModelRequest;
import com.signalforge.runtime.llm.exception.ModelGatewayException;
import com.signalforge.runtime.llm.impl.OpenAiCompatibleChatModel;
import com.signalforge.runtime.store.ToolExecutionRecord;
import com.signalforge.runtime.store.ToolExecutionStore;
import com.signalforge.runtime.tools.ToolDescriptor;
import com.signalforge.runtime.tools.ToolRegistry;
import com.signalforge.runtime.tools.impl.DocumentTool;
import com.signalforge.runtime.tools.service.ToolExecutionService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenAiCompatibleChatModelTests {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private StubOpenAiServer server;

    @BeforeEach
    void startServer() throws IOException {
        server = new StubOpenAiServer(objectMapper);
    }

    @AfterEach
    void stopServer() {
        server.close();
    }

    @Test
    void parsesFinalAnswerAndSendsUserMessage() {
        server.enqueue("""
                {"choices":[{"message":{"role":"assistant","content":"Orchestration complete."}}]}
                """);

        ChatModelResponse response = model().complete(new ChatModelRequest("Complete the mission", List.of()));

        assertThat(response.requestsTool()).isFalse();
        assertThat(response.content()).isEqualTo("Orchestration complete.");
        assertThat(server.requests()).singleElement().satisfies(request -> {
            assertThat(request.at("/messages/0/role").asText()).isEqualTo("user");
            assertThat(request.at("/messages/0/content").asText()).isEqualTo("Complete the mission");
            assertThat(request.has("tools")).isFalse();
        });
    }

    @Test
    void parsesNativeToolCallAndSendsToolDefinitions() {
        server.enqueue("""
                {"choices":[{"message":{"role":"assistant","tool_calls":[{"id":"call_123","type":"function","function":{"name":"document","arguments":"{\\"content\\":\\"SignalForge evidence\\"}"}}]}}]}
                """);

        ChatModelResponse response = model().complete(new ChatModelRequest(
                "Read the document", List.of(new ToolDescriptor("document", "Extract text"))));

        assertThat(response.requestsTool()).isTrue();
        assertThat(response.toolCall().id()).isEqualTo("call_123");
        assertThat(response.toolCall().name()).isEqualTo("document");
        assertThat(response.toolCall().arguments()).containsEntry("content", "SignalForge evidence");
        assertThat(server.requests()).singleElement().satisfies(request -> {
            assertThat(request.at("/tool_choice").asText()).isEqualTo("auto");
            assertThat(request.at("/tools/0/function/name").asText()).isEqualTo("document");
        });
    }

    @Test
    void rejectsMalformedToolArguments() {
        server.enqueue("""
                {"choices":[{"message":{"role":"assistant","tool_calls":[{"id":"call_123","type":"function","function":{"name":"document","arguments":"not-json"}}]}}]}
                """);

        assertThatThrownBy(() -> model().complete(new ChatModelRequest(
                "Read the document", List.of(new ToolDescriptor("document", "Extract text")))))
                .isInstanceOf(ModelGatewayException.class)
                .hasMessageContaining("Could not parse chat model response");
    }

    @Test
    void executesNativeToolCallLoopWithMatchingToolCallId() {
        server.enqueue("""
                {"model":"served-model","usage":{"prompt_tokens":11,"completion_tokens":3},"choices":[{"message":{"role":"assistant","tool_calls":[{"id":"call_document_1","type":"function","function":{"name":"document","arguments":"{\\"content\\":\\"SignalForge coordinates execution.\\"}"}}]}}]}
                """);
        server.enqueue("""
                {"model":"served-model","usage":{"prompt_tokens":19,"completion_tokens":5},"choices":[{"message":{"role":"assistant","content":"Document processing is complete."}}]}
                """);

        RecordingToolExecutionStore executionStore = new RecordingToolExecutionStore();
        ToolRegistry toolRegistry = new ToolRegistry(List.of(new DocumentTool()));
        AgentToolLoopService toolLoop = new AgentToolLoopService(
                toolRegistry, new ToolExecutionService(toolRegistry, executionStore), 3);
        AgentExecutionContext context = new AgentExecutionContext(
                UUID.randomUUID(), UUID.randomUUID(), "research",
                null, null, null, List.of(), Map.of());

        String output = toolLoop.execute(model(), "Read the supplied document", context);

        assertThat(output).isEqualTo("Document processing is complete.");
        assertThat(context.telemetry().provider()).isEqualTo("openai-compatible");
        assertThat(context.telemetry().model()).isEqualTo("served-model");
        assertThat(context.telemetry().inputTokens()).isEqualTo(30);
        assertThat(context.telemetry().outputTokens()).isEqualTo(8);
        assertThat(context.telemetry().durationMs()).isPositive();
        assertThat(executionStore.records).singleElement();
        assertThat(server.requests()).hasSize(2);
        JsonNode secondRequest = server.requests().get(1);
        assertThat(secondRequest.at("/messages/1/tool_calls/0/id").asText()).isEqualTo("call_document_1");
        assertThat(secondRequest.at("/messages/2/role").asText()).isEqualTo("tool");
        assertThat(secondRequest.at("/messages/2/tool_call_id").asText()).isEqualTo("call_document_1");
        assertThat(secondRequest.at("/messages/2/content").asText())
                .contains("SignalForge coordinates execution.");
    }

    @Test
    void sendsDocumentParameterSchemaFromRegistry() {
        server.enqueue("""
                {"choices":[{"message":{"role":"assistant","content":"Done."}}]}
                """);
        ToolRegistry registry = new ToolRegistry(List.of(new DocumentTool()));
        model().complete(new ChatModelRequest("Summarize the document", registry.descriptors()));
        JsonNode schema = server.requests().get(0).at("/tools/0/function/parameters");
        assertThat(schema.at("/properties/content/type").asText()).isEqualTo("string");
        assertThat(schema.at("/required/0").asText()).isEqualTo("content");
        assertThat(schema.path("additionalProperties").asBoolean()).isFalse();
    }
    private OpenAiCompatibleChatModel model() {
        return new OpenAiCompatibleChatModel(
                RestClient.builder(), objectMapper, server.baseUrl(), "test-key", "test-model");
    }

    private static class RecordingToolExecutionStore implements ToolExecutionStore {

        private final List<ToolExecutionRecord> records = new ArrayList<>();

        @Override
        public void save(ToolExecutionRecord execution) {
            records.add(execution);
        }
    }

    private static class StubOpenAiServer implements AutoCloseable {

        private final ObjectMapper objectMapper;
        private final HttpServer server;
        private final Queue<String> responses = new ArrayDeque<>();
        private final List<JsonNode> requests = new ArrayList<>();

        private StubOpenAiServer(ObjectMapper objectMapper) throws IOException {
            this.objectMapper = objectMapper;
            this.server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            this.server.createContext("/chat/completions", this::handleRequest);
            this.server.start();
        }

        private void enqueue(String response) {
            responses.add(response);
        }

        private List<JsonNode> requests() {
            return requests;
        }

        private String baseUrl() {
            return "http://localhost:" + server.getAddress().getPort();
        }

        private void handleRequest(HttpExchange exchange) throws IOException {
            requests.add(objectMapper.readTree(exchange.getRequestBody().readAllBytes()));
            String response = responses.poll();
            if (response == null) {
                exchange.sendResponseHeaders(500, -1);
                return;
            }
            byte[] responseBytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, responseBytes.length);
            exchange.getResponseBody().write(responseBytes);
            exchange.close();
        }

        @Override
        public void close() {
            server.stop(0);
        }
    }
}
