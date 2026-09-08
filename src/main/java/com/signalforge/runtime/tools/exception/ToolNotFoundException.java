package com.signalforge.runtime.tools.exception;

public class ToolNotFoundException extends RuntimeException {

    public ToolNotFoundException(String toolName) {
        super("No tool is registered with name: " + toolName);
    }
}
