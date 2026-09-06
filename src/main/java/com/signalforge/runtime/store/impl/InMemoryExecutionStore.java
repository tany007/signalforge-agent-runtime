package com.signalforge.runtime.store.impl;

import com.signalforge.runtime.store.AgentExecutionRecord;
import com.signalforge.runtime.store.ExecutionStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Repository
@ConditionalOnProperty(
        name = "signalforge.execution-store",
        havingValue = "in-memory",
        matchIfMissing = true)
public class InMemoryExecutionStore implements ExecutionStore {

    private final Map<UUID, AgentExecutionRecord> executions = new ConcurrentHashMap<>();

    @Override
    public void save(AgentExecutionRecord execution) {
        executions.put(execution.executionId(), execution);
    }
}
