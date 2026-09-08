package com.signalforge.runtime.tools;

import com.signalforge.runtime.tools.enums.ToolStatus;

import java.util.Map;

public record ToolResult(
        String toolName,
        ToolStatus status,
        String output,
        String error,
        Map<String, Object> metadata) {

    public ToolResult {
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    public static ToolResult completed(
            ToolRequest request, String output, Map<String, Object> metadata) {
        return new ToolResult(request.toolName(), ToolStatus.COMPLETED, output, null, metadata);
    }

    public static ToolResult failed(ToolRequest request, String error) {
        return new ToolResult(request.toolName(), ToolStatus.FAILED, null, error, Map.of());
    }
}
