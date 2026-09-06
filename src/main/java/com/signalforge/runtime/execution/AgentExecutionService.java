package com.signalforge.runtime.execution;

import org.springframework.stereotype.Service;

@Service
public class AgentExecutionService {

    private final AgentExecutionEngine executionEngine;

    public AgentExecutionService(AgentExecutionEngine executionEngine) {
        this.executionEngine = executionEngine;
    }

    public AgentExecutionResult execute(AgentExecutionRequest request) {
        return executionEngine.execute(request);
    }
}
