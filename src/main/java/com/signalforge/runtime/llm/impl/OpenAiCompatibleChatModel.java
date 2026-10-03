package com.signalforge.runtime.llm.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.signalforge.runtime.llm.ChatModel;
import com.signalforge.runtime.llm.ChatModelRequest;
import com.signalforge.runtime.llm.ChatModelResponse;
import com.signalforge.runtime.llm.Exception.ModelGatewayException;
import com.signalforge.runtime.llm.ToolCall;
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
            body.put("messages", List.of(Map.of(
                    "role", "user",
                    "content", request.prompt()
            )));

            List<ToolDescriptor> tools = request.tools();
            if (tools != null && !tools.isEmpty()) {
                List<Map<String, Object>> toolDefs = tools.stream()
                        .map(d -> Map.<String, Object>of(
                                "type", "function",
                                "function", Map.of(
                                        "name", d.name(),
                                        "description", d.description(),
                                        "parameters", Map.of(
                                                "type", "object",
                                                "properties", Map.of(),
                                                "additionalProperties", true
                                        )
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
                return ChatModelResponse.toolCall(new ToolCall(name, args));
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
}
