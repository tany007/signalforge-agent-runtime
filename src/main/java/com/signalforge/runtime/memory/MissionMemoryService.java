package com.signalforge.runtime.memory;

import com.signalforge.runtime.execution.AgentExecutionContext;

public interface MissionMemoryService {

    Object load(AgentExecutionContext context);

    void save(AgentExecutionContext context, Object memory);
}
