package com.signalforge.runtime.tools.impl;

import com.signalforge.runtime.agents.support.AgentPromptValues;
import com.signalforge.runtime.execution.*;
import com.signalforge.runtime.llm.*;
import com.signalforge.runtime.tools.*;
import com.signalforge.runtime.tools.impl.TavilySearchTool;
import com.signalforge.runtime.tools.enums.ToolStatus;
import com.signalforge.runtime.tools.service.ToolExecutionService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class TavilySearchToolTests {
    @Test
    void blankDocumentFetchesNewsAndForwardsSources() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("https://api.tavily.com/search"))
                .andExpect(header("Authorization", "Bearer test-key"))
                .andExpect(jsonPath("$.topic").value("news"))
                .andExpect(jsonPath("$.time_range").value("week"))
                .andRespond(withSuccess("""
                        {"results":[{"title":"News","url":"https://example.org/news",
                        "published_date":"2026-01-01","content":"A report was released.\\nRetrieved news sources\\nMore details."}]}
                        """, MediaType.APPLICATION_JSON));
        var registry = new ToolRegistry(List.of(new TavilySearchTool(builder.baseUrl("https://api.tavily.com").build(), "test-key")));
        var loop = new AgentToolLoopService(registry, new ToolExecutionService(registry, record -> {}), 5);
        var context = new AgentExecutionContext(UUID.randomUUID(), UUID.randomUUID(), "RESEARCH",
                "Recent news", null, null, null, List.of(), Map.of("documentText", " "));
        ChatModel model = new ChatModel() {
            public String complete(String prompt) { throw new AssertionError(); }
            public ChatModelResponse complete(ChatModelRequest request) {
                if (request.messages().size() == 1) {
                    assertThat(request.toolChoice()).isEqualTo(ToolChoice.REQUIRED);
                    return ChatModelResponse.toolCall(new ToolCall("tavily_search", Map.of("query", "news")));
                }
                assertThat(request.messages().getLast().content()).contains("https://example.org/news");
                return ChatModelResponse.finalAnswer("Findings\nRetrieved news sources\nModel notes");
            }
        };
        String output = loop.execute(model, "Research", context);
        server.verify();
        assertThat(output).isEqualTo("Findings\nRetrieved news sources\nModel notes");
        String sources = context.researchSources().text();
        assertThat(sources).isEqualTo("News | 2026-01-01 | https://example.org/news\n"
                + "A report was released.\nRetrieved news sources\nMore details.");
        for (String stage : List.of("FACT_CHECK", "WRITING")) {
            var downstream = new AgentExecutionContext(context.missionId(), UUID.randomUUID(), stage,
                    null, null, null, List.of(), Map.of("researchOutput", output, "sources", sources));
            var values = AgentPromptValues.forContext(downstream, registry);
            assertThat(values.get("researchOutput")).isEqualTo(output);
            assertThat(values.get("sources")).isEqualTo(sources);
        }
    }

    private static final String SEARCH_URL = "https://api.tavily.com/search";

    @Test
    void returnsOnlyUsableSourcesWithMetadata() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(SEARCH_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.query").value("news"))
                .andExpect(jsonPath("$.max_results").value(5))
                .andRespond(withSuccess(validBody(), MediaType.APPLICATION_JSON));

        ToolResult result = invoke(new TavilySearchTool(builder.baseUrl("https://api.tavily.com").build(), "test-key"),
                Map.of("query", "news"));

        server.verify();
        assertThat(result.status()).isEqualTo(ToolStatus.COMPLETED);
        assertThat(result.output()).isEqualTo(
                "News | 2026-01-01 | https://example.org/news\nA report was released."
                        + "\n\n"
                        + "HTTP Story | Date unavailable | http://example.net/story\nSecond body.");
        assertThat(result.metadata()).containsEntry("count", 2);
    }

    @Test
    void failsWhenResultsAreEmpty() {
        assertNoUsableSources("{\"results\":[]}");
    }

    @Test
    void failsWhenEveryResultIsUnusable() {
        assertNoUsableSources("""
                {"results":[
                  {"title":"No body","url":"https://example.org/a","content":"   "},
                  {"title":"Bad scheme","url":"ftp://example.org/b","content":"Text"},
                  {"title":"No url","content":"Text"}
                ]}
                """);
    }

    @Test
    void failsWhenResponseBodyIsEmpty() {
        assertNoUsableSources("");
    }

    @Test
    void failsWithoutCallingTavilyWhenKeyIsMissing() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();

        ToolResult result = invoke(new TavilySearchTool(builder.baseUrl("https://api.tavily.com").build(), "  "),
                Map.of("query", "news"));

        server.verify();
        assertThat(result.status()).isEqualTo(ToolStatus.FAILED);
        assertThat(result.error()).isEqualTo("Set TAVILY_API_KEY to enable news search.");
    }

    @Test
    void failsWithoutCallingTavilyWhenQueryIsBlankOrMissing() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        var tool = new TavilySearchTool(builder.baseUrl("https://api.tavily.com").build(), "test-key");

        assertThat(invoke(tool, Map.of()).error()).isEqualTo("Tavily requires a nonblank query.");
        assertThat(invoke(tool, Map.of("query", "  ")).error()).isEqualTo("Tavily requires a nonblank query.");
        assertThat(invoke(tool, Map.of("query", 42)).error()).isEqualTo("Tavily requires a nonblank query.");

        server.verify();
    }

    @Test
    void failsGracefullyOnUnauthorizedResponse() {
        assertHttpFailure(withStatus(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void failsGracefullyOnRateLimitResponse() {
        assertHttpFailure(withStatus(HttpStatus.TOO_MANY_REQUESTS));
    }

    @Test
    void failsGracefullyOnServerError() {
        assertHttpFailure(withServerError());
    }

    @Test
    void failsGracefullyOnTimeout() {
        assertHttpFailure(request -> {
            throw new SocketTimeoutException("read timed out");
        });
    }

    private static void assertNoUsableSources(String body) {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(SEARCH_URL))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        ToolResult result = invoke(new TavilySearchTool(builder.baseUrl("https://api.tavily.com").build(), "test-key"),
                Map.of("query", "news"));

        server.verify();
        assertThat(result.status()).isEqualTo(ToolStatus.FAILED);
        assertThat(result.error()).isEqualTo("No usable recent news sources found.");
        assertThat(result.output()).isNull();
    }

    private static void assertHttpFailure(ResponseCreator responseCreator) {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo(SEARCH_URL)).andRespond(responseCreator);

        ToolResult result = invoke(new TavilySearchTool(builder.baseUrl("https://api.tavily.com").build(), "test-key"),
                Map.of("query", "news"));

        server.verify();
        assertThat(result.status()).isEqualTo(ToolStatus.FAILED);
        assertThat(result.error()).isEqualTo("Tavily news search failed.");
    }

    private static ToolResult invoke(TavilySearchTool tool, Map<String, Object> arguments) {
        return tool.invoke(new ToolRequest(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), TavilySearchTool.NAME, arguments));
    }

    private static String validBody() {
        return """
                {"results":[
                  {"title":"News","url":"https://example.org/news",
                   "published_date":"2026-01-01","content":"A report was released."},
                  {"title":"HTTP Story","url":"http://example.net/story","content":"Second body."},
                  {"title":"No body","url":"https://example.org/empty","content":" "},
                  {"title":"Bad scheme","url":"ftp://example.org/file","content":"Text"}
                ]}
                """;
    }
}
