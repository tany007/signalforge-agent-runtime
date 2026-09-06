package com.signalforge.runtime.llm.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.signalforge.runtime.llm.ChatModel;
import com.signalforge.runtime.llm.ChatModelFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class ConfigurableChatModelFactory implements ChatModelFactory {

    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;
    private final String provider;
    private final String baseUrl;
    private final String apiKey;
    private final String defaultModel;

    public ConfigurableChatModelFactory(
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            @Value("${signalforge.llm.provider:stub}") String provider,
            @Value("${signalforge.llm.base-url:https://api.openai.com/v1}") String baseUrl,
            @Value("${signalforge.llm.api-key:}") String apiKey,
            @Value("${signalforge.llm.model:gpt-4o-mini}") String defaultModel) {
        this.restClientBuilder = restClientBuilder;
        this.objectMapper = objectMapper;
        this.provider = provider;
        this.baseUrl = baseUrl;
        this.apiKey = apiKey;
        this.defaultModel = defaultModel;
    }

    @Override
    public ChatModel create(String model) {
        String selectedModel = model == null || model.isBlank() ? defaultModel : model;
        if ("openai-compatible".equalsIgnoreCase(provider) && !apiKey.isBlank()) {
            return new OpenAiCompatibleChatModel(
                    restClientBuilder, objectMapper, baseUrl, apiKey, selectedModel);
        }
        return new FallbackChatModel(selectedModel);
    }
}
