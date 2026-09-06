package com.signalforge.runtime.llm;

public interface ChatModelFactory {

    ChatModel create(String model);
}
