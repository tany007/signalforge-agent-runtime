package com.signalforge.runtime.llm;

import com.signalforge.runtime.tools.ToolDescriptor;

import java.util.List;

public record ChatModelRequest(List<ChatMessage> messages, List<ToolDescriptor> tools) {

    public ChatModelRequest(String prompt, List<ToolDescriptor> tools) {
        this(List.of(ChatMessage.user(prompt)), tools);
    }

    public ChatModelRequest(List<ChatMessage> messages, List<ToolDescriptor> tools) {
        this.messages = messages == null ? List.of() : List.copyOf(messages);
        this.tools = tools == null ? List.of() : List.copyOf(tools);
    }

    public String prompt() {
        return messages.isEmpty() ? "" : messages.get(messages.size() - 1).content();
    }
}