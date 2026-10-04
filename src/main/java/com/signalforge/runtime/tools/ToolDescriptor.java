package com.signalforge.runtime.tools;

import java.util.Map;

public record ToolDescriptor(
        String name,
        String description,
        Map<String, Object> parameters) {

    public ToolDescriptor(String name, String description) {
        this(name, description, Map.of(
                "type", "object",
                "properties", Map.of(),
                "additionalProperties", true));
    }
}