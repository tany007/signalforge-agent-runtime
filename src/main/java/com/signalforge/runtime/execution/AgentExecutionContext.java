package com.signalforge.runtime.execution;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record AgentExecutionContext(
        UUID missionId,
        UUID executionId,
        String agentType,
        String input,
        Object mission,
        Object workflowExecution,
        Object memory,
        List<Object> documents,
        Map<String, Object> variables,
        ModelCallTelemetry telemetry,
        ResearchSources researchSources) {

    public static final class ResearchSources {
        private String text;

        void set(String text) {
            this.text = text;
        }

        public String text() {
            return text;
        }
    }

    public AgentExecutionContext(UUID missionId, UUID executionId, String agentType, String input,
            Object mission, Object workflowExecution, Object memory, List<Object> documents,
            Map<String, Object> variables) {
        this(missionId, executionId, agentType, input, mission, workflowExecution, memory,
                documents, variables, new ModelCallTelemetry(), new ResearchSources());
    }

    /**
     * Backward-compatible constructor for callers using the original context shape.
     * New execution requests should use {@link #from(AgentExecutionRequest)} so input
     * can be carried into prompt construction.
     */
    public AgentExecutionContext(
            UUID missionId,
            UUID executionId,
            String agentType,
            Object mission,
            Object workflowExecution,
            Object memory,
            List<Object> documents,
            Map<String, Object> variables) {
        this(missionId, executionId, agentType, null, mission, workflowExecution,
                memory, documents, variables);
    }

    public AgentExecutionContext {
        documents = documents == null ? List.of() : List.copyOf(documents);
        variables = variables == null ? Map.of() : Collections.unmodifiableMap(variables);
    }

    public static AgentExecutionContext from(AgentExecutionRequest request) {
        return new AgentExecutionContext(
                request.missionId(), request.executionId(), request.agentType(), request.input(),
                null, null, null, List.of(), request.variables());
    }

    public AgentExecutionContext withMemory(Object loadedMemory) {
        return new AgentExecutionContext(
                missionId, executionId, agentType, input, mission, workflowExecution,
                loadedMemory, documents, variables, telemetry, researchSources);
    }
}
