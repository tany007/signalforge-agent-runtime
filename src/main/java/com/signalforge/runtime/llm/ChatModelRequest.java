package com.signalforge.runtime.llm;

import com.signalforge.runtime.tools.ToolDescriptor;

import java.util.List;

public record ChatModelRequest(String prompt, List<ToolDescriptor> tools) {

    public ChatModelRequest {
        tools = tools == null ? List.of() : List.copyOf(tools);
    }
}