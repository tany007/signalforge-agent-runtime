package com.signalforge.runtime.tools.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.signalforge.runtime.tools.RuntimeTool;
import com.signalforge.runtime.tools.ToolRequest;
import com.signalforge.runtime.tools.ToolResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class TavilySearchTool implements RuntimeTool {
    public static final String NAME = "tavily_search";
    private final RestClient client;
    private final String key;

    @org.springframework.beans.factory.annotation.Autowired
    public TavilySearchTool(RestClient.Builder builder, @Value("${TAVILY_API_KEY:}") String key) {
        this(configuredClient(builder), key);
    }

    TavilySearchTool(RestClient client, String key) {
        this.client = client;
        this.key = key;
    }

    private static RestClient configuredClient(RestClient.Builder builder) {
        var timeouts = new SimpleClientHttpRequestFactory();
        timeouts.setConnectTimeout(5000);
        timeouts.setReadTimeout(20000);
        return builder.clone().baseUrl("https://api.tavily.com")
                .requestFactory(timeouts).build();
    }

    public String name() { return NAME; }

    public String description() {
        return "Search news from the last week using a concise public search query.";
    }

    public Map<String, Object> parameterSchema() {
        return Map.of("type", "object", "properties", Map.of("query", Map.of("type", "string")),
                "required", List.of("query"), "additionalProperties", false);
    }

    public ToolResult invoke(ToolRequest request) {
        if (key.isBlank()) {
            return ToolResult.failed(request, "Set TAVILY_API_KEY to enable news search.");
        }
        if (!(request.arguments().get("query") instanceof String query) || query.isBlank()) {
            return ToolResult.failed(request, "Tavily requires a nonblank query.");
        }
        JsonNode response;
        try {
            response = client.post().uri("/search").headers(h -> h.setBearerAuth(key))
                    .body(Map.of("query", query, "topic", "news", "time_range", "week", "max_results", 5))
                    .retrieve().body(JsonNode.class);
        } catch (RestClientException ex) {
            return ToolResult.failed(request, "Tavily news search failed.");
        }
        List<String> sources = new ArrayList<>();
        if (response != null) {
            for (JsonNode result : response.path("results")) {
                String url = result.path("url").asText("");
                String text = result.path("content").asText("");
                if (!(url.startsWith("https://") || url.startsWith("http://")) || text.isBlank()) continue;
                sources.add(result.path("title").asText("") + " | "
                        + result.path("published_date").asText("Date unavailable") + " | " + url
                        + "\n" + text);
            }
        }
        if (sources.isEmpty()) return ToolResult.failed(request, "No usable recent news sources found.");
        return ToolResult.completed(request, String.join("\n\n", sources), Map.of("count", sources.size()));
    }
}
