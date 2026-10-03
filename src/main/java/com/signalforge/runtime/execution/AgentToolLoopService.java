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
        String nextPrompt = prompt;
        for (int iteration = 0; iteration < maxIterations; iteration++) {
            ChatModelResponse response = model.complete(
                    new ChatModelRequest(nextPrompt, toolRegistry.descriptors()));
            if (!response.requestsTool()) {
                return response.content();
            }

            ToolCall call = response.toolCall();
            ToolResult result = toolExecutionService.execute(new ToolRequest(
                    UUID.randomUUID(), context.executionId(), context.missionId(),
                    call.name(), call.arguments()));
            nextPrompt = appendToolResult(nextPrompt, call, result);
        }
        throw new AgentExecutionException(
                "Agent exceeded maximum tool-call iterations: " + maxIterations);
    }

    private String appendToolResult(String prompt, ToolCall call, ToolResult result) {
        String output = result.status().name() + ": "
                + (result.status().name().equals("COMPLETED")
                ? result.output() : result.error());
        return prompt + "\n\nTool call: " + call.name()
                + "\nTool result: " + output
                + "\nContinue the task and return a final answer when ready.";
    }
}
