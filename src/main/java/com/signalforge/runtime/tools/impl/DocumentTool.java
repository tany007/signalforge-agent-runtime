package com.signalforge.runtime.tools.impl;

import com.signalforge.runtime.tools.RuntimeTool;
import com.signalforge.runtime.tools.ToolRequest;
import com.signalforge.runtime.tools.ToolResult;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class DocumentTool implements RuntimeTool {

    @Override
    public String name() {
        return "document";
    }

    @Override
    public String description() {
        return "Extracts normalized text from an inline document supplied in the arguments.";
    }

    @Override
    public ToolResult invoke(ToolRequest request) {
        String content = valueAsString(request.arguments().get("content"));
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("Document tool requires a non-blank 'content' argument");
        }

        String normalized = content.replaceAll("\\s+", " ").trim();
        return ToolResult.completed(request, normalized, Map.of(
                "characterCount", normalized.length(),
                "operation", "extract_text"));
    }

    private String valueAsString(Object value) {
        return value instanceof String string ? string : null;
    }
}
