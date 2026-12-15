package com.signalforge.runtime.llm;

import java.util.Map;

public record ToolCall(String id, String name, Map<String, Object> arguments) {

    public ToolCall(String name, Map<String, Object> arguments) {
        this(null, name, arguments);
    }

    public ToolCall withId(String toolCallId) {
        return new ToolCall(toolCallId, name, arguments);
    }

    public ToolCall {
        arguments = arguments == null ? Map.of() : Map.copyOf(arguments);
    }
}