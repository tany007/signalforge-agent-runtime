package com.signalforge.runtime;

import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.execution.AgentToolLoopService;
import com.signalforge.runtime.llm.*;
import com.signalforge.runtime.store.ToolExecutionRecord;
import com.signalforge.runtime.store.ToolExecutionStore;
import com.signalforge.runtime.tools.ToolRegistry;
import com.signalforge.runtime.tools.impl.DocumentTool;
import com.signalforge.runtime.tools.service.ToolExecutionService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AgentToolLoopServiceTests {

    @Test
    void executesToolCallAndReturnsFinalModelAnswer() {
        RecordingStore store = new RecordingStore();
        ToolExecutionService toolService = new ToolExecutionService(
                new ToolRegistry(List.of(new DocumentTool())), store);
        AgentToolLoopService loop = new AgentToolLoopService(
                new ToolRegistry(List.of(new DocumentTool())), toolService, 3);
        AgentExecutionContext context = new AgentExecutionContext(
                UUID.randomUUID(), UUID.randomUUID(), "research",
                null, null, null, List.of(), Map.of());
        ScriptedModel model = new ScriptedModel();

        String output = loop.execute(model, "Read the document", context);

        assertThat(output).isEqualTo("Final answer using document content.");
        assertThat(model.requests).hasSize(2);
        assertThat(model.requests.get(1).messages())
                .extracting(ChatMessage::role)
                .containsExactly("user", "assistant", "tool");
        assertThat(model.requests.get(1).messages().get(2).content())
                .contains("SignalForge coordinates execution.");
        assertThat(store.records).singleElement();
    }

    @Test
    void repeatedInvalidDocumentCallsFailWithUsefulError() {
        RecordingStore store = new RecordingStore();
        ToolRegistry registry = new ToolRegistry(List.of(new DocumentTool()));
        AgentToolLoopService loop = new AgentToolLoopService(
                registry, new ToolExecutionService(registry, store), 5);
        AgentExecutionContext context = new AgentExecutionContext(
                UUID.randomUUID(), UUID.randomUUID(), "research",
                null, null, null, List.of(), Map.of());
        ChatModel model = new ChatModel() {
            public String complete(String prompt) { return prompt; }
            public ChatModelResponse complete(ChatModelRequest request) {
                return ChatModelResponse.toolCall(new ToolCall("document", Map.of()));
            }
        };
        assertThatThrownBy(() -> loop.execute(model, "Read document", context))
                .isInstanceOf(com.signalforge.runtime.execution.AgentExecutionException.class)
                .hasMessageContaining("repeatedly failed").hasMessageContaining("content");
        assertThat(store.records).hasSize(2).allSatisfy(record -> {
            assertThat(record.status()).isEqualTo(com.signalforge.runtime.execution.ExecutionStatus.FAILED);
            assertThat(record.error()).contains("content");
        });
    }
    private static class ScriptedModel implements ChatModel {

        private final List<ChatModelRequest> requests = new ArrayList<>();

        @Override
        public String complete(String prompt) {
            return prompt;
        }

        @Override
        public ChatModelResponse complete(ChatModelRequest request) {
            requests.add(request);
            if (requests.size() == 1) {
                return ChatModelResponse.toolCall(new ToolCall("document", Map.of(
                        "content", "SignalForge\ncoordinates execution.")));
            }
            return ChatModelResponse.finalAnswer("Final answer using document content.");
        }
    }

    private static class RecordingStore implements ToolExecutionStore {

        private final List<ToolExecutionRecord> records = new ArrayList<>();

        @Override
        public void save(ToolExecutionRecord execution) {
            records.add(execution);
        }
    }
}
