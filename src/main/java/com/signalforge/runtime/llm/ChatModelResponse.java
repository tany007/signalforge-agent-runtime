package com.signalforge.runtime.llm;

public record ChatModelResponse(String content, ToolCall toolCall, String model,
                                long inputTokens, long outputTokens) {

    public ChatModelResponse(String content, ToolCall toolCall) {
        this(content, toolCall, null, 0, 0);
    }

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
