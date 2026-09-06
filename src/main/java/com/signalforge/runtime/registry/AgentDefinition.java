package com.signalforge.runtime.registry;

import com.signalforge.runtime.execution.AgentExecutionContext;

public interface AgentDefinition {

    String id();

    WorkflowStage stage();

    String description();

    String execute(AgentExecutionContext context);
}
