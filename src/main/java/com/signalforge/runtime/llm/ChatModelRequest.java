package com.signalforge.runtime.llm;

import com.signalforge.runtime.tools.ToolDescriptor;

import java.util.ArrayList;
import java.util.List;

public record ChatModelRequest(List<ChatMessage> messages, List<ToolDescriptor> tools, ToolChoice toolChoice) {

    public ChatModelRequest {
        messages = messages == null ? List.of() : List.copyOf(messages);
        tools = tools == null ? List.of() : List.copyOf(tools);
        toolChoice = toolChoice == null ? ToolChoice.AUTO : toolChoice;
    }

    public ChatModelRequest(String prompt, List<ToolDescriptor> tools) {
        this(List.of(ChatMessage.user(prompt)), tools, ToolChoice.AUTO);
    }

    public String prompt() {
        return messages.stream()
                .filter(message -> "user".equals(message.role()))
                .map(ChatMessage::content)
                .reduce((first, second) -> second)
                .orElse("");
    }

    public ChatModelRequest appendAssistantToolCall(ToolCall toolCall) {
        List<ChatMessage> updatedMessages = new ArrayList<>(messages);
        updatedMessages.add(ChatMessage.assistantToolCall(toolCall));
        return new ChatModelRequest(updatedMessages, tools, toolChoice);
    }

    public ChatModelRequest appendToolResult(String toolCallId, String content) {
        List<ChatMessage> updatedMessages = new ArrayList<>(messages);
        updatedMessages.add(ChatMessage.toolResult(toolCallId, content));
        return new ChatModelRequest(updatedMessages, tools, toolChoice);
    }
}