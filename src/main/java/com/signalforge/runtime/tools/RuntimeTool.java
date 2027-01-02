package com.signalforge.runtime.tools;

import java.util.Map;

public interface RuntimeTool {

    String name();

    String description();

    default Map<String, Object> parameterSchema() {
        return Map.of("type", "object", "properties", Map.of(), "additionalProperties", true);
    }

    ToolResult invoke(ToolRequest request);
}
