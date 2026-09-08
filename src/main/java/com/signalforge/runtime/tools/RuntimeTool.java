package com.signalforge.runtime.tools;

public interface RuntimeTool {

    String name();

    String description();

    ToolResult invoke(ToolRequest request);
}
