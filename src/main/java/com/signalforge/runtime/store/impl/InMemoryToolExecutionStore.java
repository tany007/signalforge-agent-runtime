package com.signalforge.runtime.store.impl;

import com.signalforge.runtime.store.ToolExecutionRecord;
import com.signalforge.runtime.store.ToolExecutionStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Repository
@ConditionalOnProperty(
        name = "signalforge.execution-store",
        havingValue = "in-memory",
        matchIfMissing = true)
public class InMemoryToolExecutionStore implements ToolExecutionStore {

    private final Map<UUID, ToolExecutionRecord> executions = new ConcurrentHashMap<>();

    @Override
    public void save(ToolExecutionRecord execution) {
        executions.put(execution.toolExecutionId(), execution);
    }

    public List<ToolExecutionRecord> all() {
        return executions.values().stream().toList();
    }
}
