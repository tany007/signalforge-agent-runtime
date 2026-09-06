package com.signalforge.runtime.memory;

import com.signalforge.runtime.execution.AgentExecutionContext;

public interface ConversationMemoryService {

    Object load(AgentExecutionContext context);

    void save(AgentExecutionContext context, Object entry);
}
