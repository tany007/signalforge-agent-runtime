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

    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(ToolExecutionService.class);

    private final ToolRegistry toolRegistry;
    private final ToolExecutionStore executionStore;

    public ToolExecutionService(ToolRegistry toolRegistry, ToolExecutionStore executionStore) {
        this.toolRegistry = toolRegistry;
        this.executionStore = executionStore;
    }

    public ToolResult execute(ToolRequest request) {
        Instant startTime = Instant.now();
        if (log.isDebugEnabled()) {
            log.debug("Executing tool '{}' for agentExecutionId={} missionId={}",
                    request != null ? request.toolName() : null,
                    request != null ? request.agentExecutionId() : null,
                    request != null ? request.missionId() : null);
        }
        try {
            validate(request);
            RuntimeTool tool = toolRegistry.getRequired(request.toolName());
            ToolResult result = tool.invoke(request);
            ExecutionStatus status = result.status() == ToolStatus.COMPLETED
                    ? ExecutionStatus.COMPLETED : ExecutionStatus.FAILED;
            save(request, startTime, status, result.error());
            log.info("Tool '{}' finished with status={} in {} ms",
                    request.toolName(), status,
                    java.time.Duration.between(startTime, java.time.Instant.now()).toMillis());
            return result;
        } catch (RuntimeException exception) {
            save(request, startTime, ExecutionStatus.FAILED, exception.getMessage());
            log.warn("Tool '{}' failed in {} ms: {}",
                    request != null ? request.toolName() : null,
                    java.time.Duration.between(startTime, java.time.Instant.now()).toMillis(),
                    exception.toString());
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
        if (request.toolExecutionId() == null) {
            throw new IllegalArgumentException("Tool request must include a toolExecutionId");
        }
        if (request.agentExecutionId() == null) {
            throw new IllegalArgumentException("Tool request must include an agentExecutionId");
        }
        if (request.missionId() == null) {
            throw new IllegalArgumentException("Tool request must include a missionId");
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
