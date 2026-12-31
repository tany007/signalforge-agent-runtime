package com.signalforge.runtime.agents.support;

import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.tools.ToolRegistry;

import java.util.HashMap;
import java.util.Map;

public class AgentPromptValues {

    private AgentPromptValues() {
    }

    public static Map<String, Object> forContext(AgentExecutionContext context, ToolRegistry tools) {
        Map<String, Object> values = new HashMap<>();
        values.put("input", valueOr(context.input(), "No mission input supplied."));
        values.put("memory", String.valueOf(context.memory()));
        values.put("documentText", valueOr(context.variables().get("documentText"), "No document supplied."));
        values.put("researchOutput", valueOr(context.variables().get("researchOutput"), "No research output supplied."));
        values.put("verifiedClaims", valueOr(context.variables().get("verifiedClaims"), "No fact-check output supplied."));
        Object sources = context.variables().get("sources");
        String research = String.valueOf(values.get("researchOutput"));
        String marker = com.signalforge.runtime.execution.AgentToolLoopService.SOURCES;
        int offset = research.lastIndexOf(marker);
        if (offset >= 0) {
            values.put("researchOutput", research.substring(0, offset).stripTrailing());
            if (sources == null) sources = research.substring(offset + marker.length());
        }
        values.put("sources", valueOr(sources, "No sources supplied."));
        String descriptions = tools.describeAll();
        values.put("tools", descriptions.isBlank() ? "No tools registered." : descriptions);
        return values;
    }

    public static String modelName(AgentExecutionContext context) {
        Object model = context.variables().get("model");
        return model instanceof String name ? name : null;
    }

    private static Object valueOr(Object value, String defaultValue) {
        return value == null ? defaultValue : value;
    }
}
