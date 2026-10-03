package com.signalforge.runtime.llm;

public record ChatModelResponse(String content, ToolCall toolCall) {

    public static ChatModelResponse finalAnswer(String content) {
        return new ChatModelResponse(content, null);
    }

    public static ChatModelResponse toolCall(ToolCall toolCall) {
        return new ChatModelResponse(null, toolCall);
    }

    public boolean requestsTool() {
        return toolCall != null;
    }
}
