package com.signalforge.runtime.tools;

import com.signalforge.runtime.tools.exception.ToolNotFoundException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class ToolRegistry {

    private final List<RuntimeTool> tools;
    private final Map<String, RuntimeTool> toolsByName;

    public ToolRegistry(List<RuntimeTool> tools) {
        this.tools = List.copyOf(tools);
        this.toolsByName = tools.stream()
                .collect(Collectors.toUnmodifiableMap(RuntimeTool::name, Function.identity()));
    }

    public List<RuntimeTool> all() {
        return tools;
    }

    public RuntimeTool getRequired(String name) {
        RuntimeTool tool = toolsByName.get(name);
        if (tool == null) {
            throw new ToolNotFoundException(name);
        }
        return tool;
    }

    public String describeAll() {
        return tools.stream()
                .map(tool -> tool.name() + ": " + tool.description())
                .collect(Collectors.joining("\n"));
    }

    public List<ToolDescriptor> descriptors() {
        return tools.stream()
                .map(tool -> new ToolDescriptor(tool.name(), tool.description(), tool.parameterSchema()))
                .toList();
    }
}
