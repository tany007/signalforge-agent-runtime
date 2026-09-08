package com.signalforge.runtime;

import com.signalforge.runtime.execution.ExecutionStatus;
import com.signalforge.runtime.store.ToolExecutionRecord;
import com.signalforge.runtime.store.ToolExecutionStore;
import com.signalforge.runtime.tools.ToolRegistry;
import com.signalforge.runtime.tools.ToolRequest;
import com.signalforge.runtime.tools.ToolResult;
import com.signalforge.runtime.tools.enums.ToolStatus;
import com.signalforge.runtime.tools.impl.DocumentTool;
import com.signalforge.runtime.tools.service.ToolExecutionService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ToolExecutionServiceTests {

    private final RecordingToolExecutionStore executionStore = new RecordingToolExecutionStore();
    private final ToolExecutionService service = new ToolExecutionService(
            new ToolRegistry(List.of(new DocumentTool())), executionStore);

    @Test
    void invokesDocumentToolAndRecordsCompletion() {
        ToolRequest request = request("document", Map.of(
                "content", "SignalForge\n\ncoordinates agent execution."));

        ToolResult result = service.execute(request);

        assertThat(result.status()).isEqualTo(ToolStatus.COMPLETED);
        assertThat(result.output()).isEqualTo("SignalForge coordinates agent execution.");
        assertThat(result.metadata()).containsEntry("operation", "extract_text");
        assertThat(executionStore.records).singleElement()
                .extracting(ToolExecutionRecord::status)
                .isEqualTo(ExecutionStatus.COMPLETED);
    }

    @Test
    void returnsFailureAndRecordsUnknownTool() {
        ToolRequest request = request("missing", Map.of());

        ToolResult result = service.execute(request);

        assertThat(result.status()).isEqualTo(ToolStatus.FAILED);
        assertThat(result.error()).contains("No tool is registered");
        assertThat(executionStore.records).singleElement()
                .extracting(ToolExecutionRecord::status)
                .isEqualTo(ExecutionStatus.FAILED);
    }

    private ToolRequest request(String toolName, Map<String, Object> arguments) {
        return new ToolRequest(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), toolName, arguments);
    }

    private static class RecordingToolExecutionStore implements ToolExecutionStore {

        private final List<ToolExecutionRecord> records = new ArrayList<>();

        @Override
        public void save(ToolExecutionRecord execution) {
            records.add(execution);
        }
    }
}
