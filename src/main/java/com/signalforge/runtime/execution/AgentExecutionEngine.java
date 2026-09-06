package com.signalforge.runtime.execution;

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

    public AgentExecutionEngine(AgentRegistry agentRegistry, ExecutionStore executionStore) {
        this.agentRegistry = agentRegistry;
        this.executionStore = executionStore;
    }

    public AgentExecutionResult execute(AgentExecutionRequest request) {
        AgentDefinition agent = agentRegistry.getRequired(request.agentType());
        AgentExecutionContext context = AgentExecutionContext.from(request);
        Instant startTime = Instant.now();
        try {
            String output = agent.execute(context);
            executionStore.save(new AgentExecutionRecord(
                    request.executionId(), request.missionId(), null, agent.stage().name(), agent.id(),
                    null, startTime, Instant.now(), 0, 0, ExecutionStatus.COMPLETED, null));
            return AgentExecutionResult.completed(request, output);
        } catch (RuntimeException exception) {
            executionStore.save(new AgentExecutionRecord(
                    request.executionId(), request.missionId(), null, agent.stage().name(), agent.id(),
                    null, startTime, Instant.now(), 0, 0, ExecutionStatus.FAILED, exception.getMessage()));
            throw exception;
        }
    }
}
