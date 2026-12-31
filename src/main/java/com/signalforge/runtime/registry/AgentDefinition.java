package com.signalforge.runtime.registry;

import com.signalforge.runtime.execution.AgentExecutionContext;

public interface AgentDefinition {

    String id();

    WorkflowStage stage();

    String description();

    default void validateInput(AgentExecutionContext context) {
    }

    default void validateOutput(String output) {
        if (output == null || output.isBlank()) {
            throw new IllegalStateException(id() + " returned blank output");
        }
    }

    default void requireText(Object value, String field) {
        if (!(value instanceof String text) || text.isBlank()) {
            throw new AgentInputValidationException(id() + " requires nonblank " + field);
        }
    }

    String execute(AgentExecutionContext context);
}
