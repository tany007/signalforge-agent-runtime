package com.signalforge.runtime.llm.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.signalforge.runtime.llm.ChatModel;
import com.signalforge.runtime.llm.Exception.ModelGatewayException;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

public class OpenAiCompatibleChatModel implements ChatModel {

    private final RestClient client;
    private final ObjectMapper objectMapper;
    private final String model;

    public OpenAiCompatibleChatModel(
            RestClient.Builder restClientBuilder,
            ObjectMapper objectMapper,
            String baseUrl,
            String apiKey,
            String model) {
        this.client = restClientBuilder
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build();
        this.objectMapper = objectMapper;
        this.model = model;
    }

    @Override
    public String complete(String prompt) {
        Map<String, Object> request = Map.of(
                "model", model,
                "messages", List.of(Map.of("role", "user", "content", prompt)));
        String response = client.post()
                .uri("/chat/completions")
                .contentType(MediaType.APPLICATION_JSON)
                .body(request)
                .retrieve()
                .body(String.class);
        try {
            JsonNode content = objectMapper.readTree(response).at("/choices/0/message/content");
            if (content.isMissingNode()) {
                throw new ModelGatewayException("Chat model response did not contain message content");
            }
            return content.asText();
        } catch (Exception exception) {
            throw new ModelGatewayException("Could not parse chat model response", exception);
        }
    }
}
