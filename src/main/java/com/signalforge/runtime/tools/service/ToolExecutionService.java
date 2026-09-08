package com.signalforge.runtime.tools.service;

import com.signalforge.runtime.execution.ExecutionStatus;
import com.signalforge.runtime.store.ToolExecutionRecord;
import com.signalforge.runtime.store.ToolExecutionStore;
import com.signalforge.runtime.tools.RuntimeTool;
import com.signalforge.runtime.tools.ToolRegistry;
import com.signalforge.runtime.tools.ToolRequest;
import com.signalforge.runtime.tools.ToolResult;
import com.signalforge.runtime.tools.enums.ToolStatus;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class ToolExecutionService {

    private final ToolRegistry toolRegistry;
    private final ToolExecutionStore executionStore;

    public ToolExecutionService(ToolRegistry toolRegistry, ToolExecutionStore executionStore) {
        this.toolRegistry = toolRegistry;
        this.executionStore = executionStore;
    }

    public ToolResult execute(ToolRequest request) {
        Instant startTime = Instant.now();
        try {
            validate(request);
            RuntimeTool tool = toolRegistry.getRequired(request.toolName());
            ToolResult result = tool.invoke(request);
            ExecutionStatus status = result.status() == ToolStatus.COMPLETED
                    ? ExecutionStatus.COMPLETED : ExecutionStatus.FAILED;
            save(request, startTime, status, result.error());
            return result;
        } catch (RuntimeException exception) {
            save(request, startTime, ExecutionStatus.FAILED, exception.getMessage());
            return ToolResult.failed(request, exception.getMessage());
        }
    }

    private void validate(ToolRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Tool request must not be null");
        }
        if (request.toolName() == null || request.toolName().isBlank()) {
            throw new IllegalArgumentException("Tool request must include a tool name");
        }
    }

    private void save(
            ToolRequest request,
            Instant startTime,
            ExecutionStatus status,
            String error) {
        if (request == null) {
            return;
        }
        executionStore.save(new ToolExecutionRecord(
                request.toolExecutionId(), request.agentExecutionId(), request.missionId(),
                request.toolName(), startTime, Instant.now(), status, error));
    }
}
