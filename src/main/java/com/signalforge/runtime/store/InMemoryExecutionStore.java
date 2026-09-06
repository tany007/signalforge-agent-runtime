package com.signalforge.runtime.store;

import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryExecutionStore implements ExecutionStore {

    private final Map<UUID, AgentExecutionRecord> executions = new ConcurrentHashMap<>();

    @Override
    public void save(AgentExecutionRecord execution) {
        executions.put(execution.executionId(), execution);
    }
}
