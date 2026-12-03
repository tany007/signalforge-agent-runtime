package com.signalforge.runtime.llm;

public interface ChatModel {

    String complete(String prompt);
    default ChatModelResponse complete(ChatModelRequest request) {
        return ChatModelResponse.finalAnswer(complete(request.prompt()));
    }
}
