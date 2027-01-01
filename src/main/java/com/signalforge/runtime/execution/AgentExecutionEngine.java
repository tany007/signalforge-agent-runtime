package com.signalforge.runtime.execution;

import com.signalforge.runtime.memory.RuntimeMemoryService;
import com.signalforge.runtime.registry.AgentDefinition;
import com.signalforge.runtime.registry.AgentRegistry;
import com.signalforge.runtime.store.AgentExecutionRecord;
import com.signalforge.runtime.store.ExecutionStore;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class AgentExecutionEngine {

    private final AgentRegistry agentRegistry;
    private final ExecutionStore executionStore;
    private final RuntimeMemoryService memoryService;

    public AgentExecutionEngine(
            AgentRegistry agentRegistry,
            ExecutionStore executionStore,
            RuntimeMemoryService memoryService) {
        this.agentRegistry = agentRegistry;
        this.executionStore = executionStore;
        this.memoryService = memoryService;
    }

    public AgentExecutionResult execute(AgentExecutionRequest request) {
        AgentDefinition agent = agentRegistry.getRequired(request.agentType());
        AgentExecutionContext context = AgentExecutionContext.from(request);
        Instant startTime = Instant.now();
        saveExecution(request, agent, context.telemetry(), startTime, null, ExecutionStatus.STARTED, null);
        try {
            agent.validateInput(context);
            context = context.withMemory(memoryService.load(context));
            String output = agent.execute(context);
            agent.validateOutput(output);
            memoryService.saveExecutionOutput(context, output);
            saveExecution(request, agent, context.telemetry(), startTime, Instant.now(), ExecutionStatus.COMPLETED, null);
            return AgentExecutionResult.completed(request, output, context.researchSources().text());
        } catch (RuntimeException exception) {
            saveExecution(request, agent, context.telemetry(), startTime, Instant.now(), ExecutionStatus.FAILED, exception.getMessage());
            throw exception;
        }
    }

    private void saveExecution(
            AgentExecutionRequest request,
            AgentDefinition agent,
            ModelCallTelemetry telemetry,
            Instant startTime,
            Instant endTime,
            ExecutionStatus status,
            String error) {
        executionStore.save(new AgentExecutionRecord(
                request.executionId(), request.missionId(), null, agent.stage().name(), agent.id(),
                telemetry.model(), startTime, endTime, telemetry.inputTokens(), telemetry.outputTokens(),
                status, error, telemetry.provider(), telemetry.durationMs()));
    }
}
