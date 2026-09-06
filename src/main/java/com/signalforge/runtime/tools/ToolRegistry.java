package com.signalforge.runtime.tools;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class ToolRegistry {

    private final List<RuntimeTool> tools;

    public ToolRegistry(List<RuntimeTool> tools) {
        this.tools = List.copyOf(tools);
    }

    public List<RuntimeTool> all() {
        return tools;
    }
}
