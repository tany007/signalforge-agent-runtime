package com.signalforge.runtime.llm;

public record ChatMessage(
        String role,
        String content,
        String toolCallId,
        ToolCall toolCall) {

    public static ChatMessage user(String content) {
        return new ChatMessage("user", content, null, null);
    }

    public static ChatMessage assistantToolCall(ToolCall toolCall) {
        return new ChatMessage("assistant", null, null, toolCall);
    }

    public static ChatMessage toolResult(String toolCallId, String content) {
        return new ChatMessage("tool", content, toolCallId, null);
    }
}
