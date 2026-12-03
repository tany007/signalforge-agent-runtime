package com.signalforge.runtime.llm.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.signalforge.runtime.llm.*;
import com.signalforge.runtime.llm.exception.ModelGatewayException;
import com.signalforge.runtime.tools.ToolDescriptor;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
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
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalArgumentException("baseUrl cannot be null or empty. Please set SIGNALFORGE_LLM_BASE_URL environment variable.");
        }
        if (!baseUrl.startsWith("http://") && !baseUrl.startsWith("https://")) {
            throw new IllegalArgumentException("baseUrl must start with 'http://' or 'https://'. Got: " + baseUrl);
        }

        this.client = restClientBuilder
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build();
        this.objectMapper = objectMapper;
        this.model = model;
    }

    @Override
    public String complete(String prompt) {
        ChatModelResponse response = complete(new ChatModelRequest(prompt, List.of()));
        if (response.requestsTool()) {
            // Fallback for string API: surface a helpful message if the model requested a tool.
            ToolCall call = response.toolCall();
            return "[Model requested tool: %s with arguments: %s]".formatted(
                    call.name(), call.arguments().toString());
        }
        return response.content();
    }

    @Override
    public ChatModelResponse complete(ChatModelRequest request) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("model", model);
            body.put("messages", request.messages().stream()
                    .map(this::toProviderMessage)
                    .toList());

            List<ToolDescriptor> tools = request.tools();
            if (tools != null && !tools.isEmpty()) {
                List<Map<String, Object>> toolDefs = tools.stream()
                        .map(d -> Map.<String, Object>of(
                                "type", "function",
                                "function", Map.of(
                                        "name", d.name(),
                                        "description", d.description(),
                                        "parameters", d.parameters()
                                )
                        ))
                        .toList();
                body.put("tools", toolDefs);
                body.put("tool_choice", "auto");
            }

            String raw = client.post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = objectMapper.readTree(raw);
            JsonNode message = root.at("/choices/0/message");
            if (message.isMissingNode() || message.isNull()) {
                throw new ModelGatewayException("Chat model response did not contain a message");
            }

            // Parse native tool calls (OpenAI: message.tool_calls[].function.{name,arguments})
            JsonNode toolCalls = message.get("tool_calls");
            if (toolCalls != null && toolCalls.isArray() && toolCalls.size() > 0) {
                JsonNode function = toolCalls.get(0).path("function");
                String name = function.path("name").asText(null);
                String argsString = function.path("arguments").asText("{}");
                if (name == null || name.isBlank()) {
                    throw new ModelGatewayException("tool_calls present but function.name missing");
                }
                Map<String, Object> args = objectMapper.readValue(
                        argsString,
                        new TypeReference<Map<String, Object>>() {});
                String id = toolCalls.get(0).path("id").asText(null);
                return ChatModelResponse.toolCall(new ToolCall(id, name, args));
            }

            // Otherwise parse final answer content
            String content = message.path("content").asText(null);
            if (content == null) {
                throw new ModelGatewayException("Chat model response did not contain message content");
            }
            return ChatModelResponse.finalAnswer(content);
        } catch (ModelGatewayException e) {
            throw e;
        } catch (Exception e) {
            throw new ModelGatewayException("Could not parse chat model response", e);
        }
    }

    private Map<String, Object> toProviderMessage(ChatMessage message) {
        if (message.toolCall() != null) {
            ToolCall call = message.toolCall();
            try {
                return Map.of(
                        "role", "assistant",
                        "tool_calls", List.of(Map.of(
                                "id", call.id() == null ? call.name() : call.id(),
                                "type", "function",
                                "function", Map.of(
                                        "name", call.name(),
                                        "arguments", objectMapper.writeValueAsString(call.arguments())))));
            } catch (Exception exception) {
                throw new ModelGatewayException("Could not serialize tool call", exception);
            }
        }
        if ("tool".equals(message.role())) {
            return Map.of(
                    "role", "tool",
                    "tool_call_id", message.toolCallId(),
                    "content", message.content());
        }
        return Map.of("role", message.role(), "content", message.content());
    }
}
