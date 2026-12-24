package com.signalforge.runtime.llm.impl;

import com.signalforge.runtime.llm.ChatModel;

public class FallbackChatModel implements ChatModel {

    private final String model;

    public FallbackChatModel(String model) {
        this.model = model;
    }

    @Override
    public String provider() { return "stub"; }

    @Override
    public String modelName() { return model; }

    @Override
    public String complete(String prompt) {
        return "Model provider is not configured. Prompt prepared for " + model + ":\n" + prompt;
    }
}
