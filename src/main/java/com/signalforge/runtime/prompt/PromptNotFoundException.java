package com.signalforge.runtime.prompt;

public class PromptNotFoundException extends RuntimeException {

    public PromptNotFoundException(String promptName, Throwable cause) {
        super("Prompt template could not be loaded: " + promptName, cause);
    }
}
