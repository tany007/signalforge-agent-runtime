package com.signalforge.runtime.llm;

public interface ChatModel {

    default String provider() { return null; }

    default String modelName() { return null; }

    String complete(String prompt);
    default ChatModelResponse complete(ChatModelRequest request) {
        return ChatModelResponse.finalAnswer(complete(request.prompt()));
    }
}
