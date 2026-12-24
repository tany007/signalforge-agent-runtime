package com.signalforge.runtime.execution;

import com.signalforge.runtime.llm.ChatModel;
import com.signalforge.runtime.llm.ChatModelRequest;
import com.signalforge.runtime.llm.ChatModelResponse;
import com.signalforge.runtime.llm.ToolCall;
import com.signalforge.runtime.tools.ToolRegistry;
import com.signalforge.runtime.tools.ToolRequest;
import com.signalforge.runtime.tools.ToolResult;
import com.signalforge.runtime.tools.service.ToolExecutionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AgentToolLoopService {

    private final ToolRegistry toolRegistry;
    private final ToolExecutionService toolExecutionService;
    private final int maxIterations;

    public AgentToolLoopService(
            ToolRegistry toolRegistry,
            ToolExecutionService toolExecutionService,
            @Value("${signalforge.execution.max-tool-iterations:5}") int maxIterations) {
        this.toolRegistry = toolRegistry;
        this.toolExecutionService = toolExecutionService;
        this.maxIterations = maxIterations;
    }

    public String execute(ChatModel model, String prompt, AgentExecutionContext context) {
        ChatModelRequest request = new ChatModelRequest(prompt, toolRegistry.descriptors());
        String failedTool = null;
        java.util.Map<String, Object> failedArguments = null;
        for (int iteration = 0; iteration < maxIterations; iteration++) {
            ChatModelResponse response = context.telemetry().complete(model, request);
            if (!response.requestsTool()) {
                return response.content();
            }

            ToolCall call = response.toolCall();
            String toolCallId = call.id() == null || call.id().isBlank()
                    ? "runtime_" + UUID.randomUUID() : call.id();
            call = call.withId(toolCallId);
            ToolResult result = toolExecutionService.execute(new ToolRequest(
                    UUID.randomUUID(), context.executionId(), context.missionId(),
                    call.name(), call.arguments()));
            if (result.status() == com.signalforge.runtime.tools.enums.ToolStatus.FAILED) {
                if (call.name().equals(failedTool) && call.arguments().equals(failedArguments)) {
                    throw new AgentExecutionException("Tool '" + call.name()
                            + "' repeatedly failed with the same arguments: " + result.error());
                }
                failedTool = call.name();
                failedArguments = call.arguments();
            } else {
                failedTool = null;
                failedArguments = null;
            }
            request = request
                    .appendAssistantToolCall(call)
                    .appendToolResult(toolCallId, toolResultContent(result));
        }
        throw new AgentExecutionException(
                "Agent exceeded maximum tool-call iterations: " + maxIterations);
    }

    private String toolResultContent(ToolResult result) {
        return result.status().name() + ": "
                + (result.status().name().equals("COMPLETED")
                ? result.output() : result.error());
    }
}
