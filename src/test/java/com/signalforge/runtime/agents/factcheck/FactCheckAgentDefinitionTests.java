package com.signalforge.runtime.agents.factcheck;

import com.signalforge.runtime.agents.support.AgentPromptValues;
import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.execution.AgentToolLoopService;
import com.signalforge.runtime.llm.*;
import com.signalforge.runtime.prompt.PromptTemplateService;
import com.signalforge.runtime.prompt.ClasspathPromptRepository;
import com.signalforge.runtime.tools.impl.TavilySearchTool;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.web.client.RestClient;
import com.signalforge.runtime.registry.WorkflowStage;
import com.signalforge.runtime.store.ToolExecutionRecord;
import com.signalforge.runtime.store.ToolExecutionStore;
import com.signalforge.runtime.tools.ToolRegistry;
import com.signalforge.runtime.tools.impl.DocumentTool;
import com.signalforge.runtime.tools.service.ToolExecutionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class FactCheckAgentDefinitionTests {

    @Mock
    private PromptTemplateService prompts;

    @Mock
    private ChatModelFactory models;

    @Mock
    private ToolRegistry tools;

    @Mock
    private AgentToolLoopService toolLoop;

    private FactCheckAgentDefinition factCheckAgentDefinition;

    @BeforeEach
    void setUp() {
        factCheckAgentDefinition = new FactCheckAgentDefinition(
                prompts,
                models,
                tools,
                toolLoop
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SUPPORTED: The report lists 12 missions.",
            "CONTRADICTED: The claimed total differs from the report.",
            "UNVERIFIABLE: The report omits the budget.",
            "SUPPORTED: The count matches.\nUNVERIFIABLE: The budget is unknown."
    })
    void acceptsLabeledAssessments(String output) {
        assertThatCode(() -> factCheckAgentDefinition.validateOutput(output))
                .doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "UNSUPPORTED: Evidence is missing.",
            "SUPPORTED:   ",
            "SUPPORTED: The count matches.\nThis line has no label."
    })
    void rejectsMalformedAssessments(String output) {
        assertThatThrownBy(() -> factCheckAgentDefinition.validateOutput(output))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("labeled assessment");
    }

    @Test
    void testIdReturnsFactcheck() {
        assertThat(factCheckAgentDefinition.id()).isEqualTo("factcheck");
    }

    @Test
    void testStageReturnsFactCheckStage() {
        assertThat(factCheckAgentDefinition.stage()).isEqualTo(WorkflowStage.FACT_CHECK);
    }

    @Test
    void testDescriptionIsNotEmpty() {
        String description = factCheckAgentDefinition.description();
        assertThat(description)
                .isNotEmpty()
                .contains("Checks")
                .contains("evidence");
    }

    @Test
    void testExecuteWithValidContext() {
        AgentExecutionContext context = mock(AgentExecutionContext.class);
        ChatModel chatModel = mock(ChatModel.class);

        Map<String, Object> promptValues = new HashMap<>();
        promptValues.put("input", "Test input");
        promptValues.put("memory", "Test memory");

        when(prompts.render("factcheck", promptValues)).thenReturn("Rendered fact-check prompt");
        when(models.create("test-model")).thenReturn(chatModel);
        when(toolLoop.execute(eq(chatModel), eq("Rendered fact-check prompt"), eq(context)))
                .thenReturn("Fact-check result");

        try (var agentPromptValuesStatic = mockStatic(AgentPromptValues.class)) {
            agentPromptValuesStatic
                    .when(() -> AgentPromptValues.forContext(context, tools))
                    .thenReturn(promptValues);
            agentPromptValuesStatic
                    .when(() -> AgentPromptValues.modelName(context))
                    .thenReturn("test-model");

            String result = factCheckAgentDefinition.execute(context);

            assertThat(result).isEqualTo("Fact-check result");
            verify(prompts).render("factcheck", promptValues);
            verify(models).create("test-model");
            verify(toolLoop).execute(chatModel, "Rendered fact-check prompt", context);
        }
    }

    @Test
    void testExecuteWithNullModelName() {
        AgentExecutionContext context = mock(AgentExecutionContext.class);
        ChatModel chatModel = mock(ChatModel.class);

        Map<String, Object> promptValues = new HashMap<>();
        promptValues.put("input", "Test input");

        when(prompts.render("factcheck", promptValues)).thenReturn("Rendered prompt");
        when(models.create(null)).thenReturn(chatModel);
        when(toolLoop.execute(eq(chatModel), eq("Rendered prompt"), eq(context)))
                .thenReturn("Result");

        try (var agentPromptValuesStatic = mockStatic(AgentPromptValues.class)) {
            agentPromptValuesStatic
                    .when(() -> AgentPromptValues.forContext(context, tools))
                    .thenReturn(promptValues);
            agentPromptValuesStatic
                    .when(() -> AgentPromptValues.modelName(context))
                    .thenReturn(null);

            String result = factCheckAgentDefinition.execute(context);

            assertThat(result).isEqualTo("Result");
            verify(models).create(null);
        }
    }

    @Test
    void testExecuteCallsToolLoop() {
        AgentExecutionContext context = mock(AgentExecutionContext.class);
        ChatModel chatModel = mock(ChatModel.class);
        Map<String, Object> promptValues = Map.of("key", "value");

        when(prompts.render("factcheck", promptValues)).thenReturn("Prompt");
        when(models.create("model-name")).thenReturn(chatModel);
        when(toolLoop.execute(any(ChatModel.class), any(String.class), any(AgentExecutionContext.class)))
                .thenReturn("Tool loop result");

        try (var agentPromptValuesStatic = mockStatic(AgentPromptValues.class)) {
            agentPromptValuesStatic
                    .when(() -> AgentPromptValues.forContext(context, tools))
                    .thenReturn(promptValues);
            agentPromptValuesStatic
                    .when(() -> AgentPromptValues.modelName(context))
                    .thenReturn("model-name");

            String result = factCheckAgentDefinition.execute(context);

            assertThat(result).isEqualTo("Tool loop result");
            verify(toolLoop).execute(chatModel, "Prompt", context);
        }
    }

    @Test
    void testExecuteUsesCorrectPromptTemplate() {
        AgentExecutionContext context = mock(AgentExecutionContext.class);
        ChatModel chatModel = mock(ChatModel.class);
        Map<String, Object> promptValues = new HashMap<>();

        when(prompts.render("factcheck", promptValues)).thenReturn("Rendered");
        when(models.create("model")).thenReturn(chatModel);
        when(toolLoop.execute(any(ChatModel.class), any(String.class), eq(context)))
                .thenReturn("Result");

        try (var agentPromptValuesStatic = mockStatic(AgentPromptValues.class)) {
            agentPromptValuesStatic
                    .when(() -> AgentPromptValues.forContext(context, tools))
                    .thenReturn(promptValues);
            agentPromptValuesStatic
                    .when(() -> AgentPromptValues.modelName(context))
                    .thenReturn("model");

            factCheckAgentDefinition.execute(context);

            verify(prompts).render(eq("factcheck"), anyMap());
        }
    }

    //Deterministic scenario tests
    @Nested
    class DeterministicScenarios {

        private ToolRegistry realToolRegistry;
        private AgentToolLoopService realToolLoopService;

        @BeforeEach
        void setUp() {
            realToolRegistry = new ToolRegistry(List.of(new DocumentTool()));
            ToolExecutionService toolExecutionService = new ToolExecutionService(
                    realToolRegistry, new NoOpStore());
            realToolLoopService = new AgentToolLoopService(
                    realToolRegistry, toolExecutionService, 5);
        }

        @Test
        void factcheckTemplateReceivesResearchOutputAndSources() {
            StubPromptTemplateService stubPrompts = new StubPromptTemplateService();
            FactCheckAgentDefinition agent = agentWith(stubPrompts, new ScriptedModel());
            AgentExecutionContext context = contextWith(
                    "Claims: water boils at 100°C. The moon is made of cheese.",
                    "Water boils at 100°C at sea level. Source: Physics Handbook.",
                    "Physics Handbook p.42");

            agent.execute(context);
            
            assertThat(stubPrompts.capturedTemplateName).isEqualTo("factcheck");
            assertThat(stubPrompts.capturedVariables)
                    .containsEntry("researchOutput",
                            "Claims: water boils at 100°C. The moon is made of cheese.")
                    .containsEntry("sources", "Physics Handbook p.42");
        }

        @Test
        void modelResponseContainsSupportedAndUnverifiableAssessments() {
            ScriptedModel model = new ScriptedModel(
                    "SUPPORTED: water boils at 100°C.\nUNVERIFIABLE: the moon is made of cheese.");
            FactCheckAgentDefinition agent = agentWith(new StubPromptTemplateService(), model);
            AgentExecutionContext context = contextWith(
                    "Claims: water boils at 100°C. The moon is made of cheese.",
                    "Water boils at 100°C at sea level.",
                    "Physics Handbook p.42");


            String result = agent.execute(context);

            assertThat(result)
                    .contains("SUPPORTED")
                    .contains("UNVERIFIABLE");
        }

        @Test
        void missingEvidenceIsHandledGracefully() {
            StubPromptTemplateService stubPrompts = new StubPromptTemplateService();
            FactCheckAgentDefinition agent = agentWith(stubPrompts, new ScriptedModel(
                    "UNVERIFIABLE: all claims lack evidence."));

            AgentExecutionContext context = new AgentExecutionContext(
                    UUID.randomUUID(), UUID.randomUUID(), "factcheck",
                    "Claims: the moon is made of cheese.",
                    null, null, null, List.of(),
                    Map.of("researchOutput", "The moon is made of cheese."));
            // sources key intentionally absent

            String result = agent.execute(context);

            assertThat(stubPrompts.capturedVariables)
                    .containsEntry("sources", "No sources supplied.");
            assertThat(result).contains("UNVERIFIABLE");
        }

        // helpers
        private FactCheckAgentDefinition agentWith(
                PromptTemplateService promptTemplateService, ChatModel chatModel) {
            return new FactCheckAgentDefinition(
                    promptTemplateService,
                    model -> chatModel,
                    realToolRegistry,
                    realToolLoopService);
        }

        private AgentExecutionContext contextWith(
                String researchOutput, String documentText, String sources) {
            return new AgentExecutionContext(
                    UUID.randomUUID(), UUID.randomUUID(), "factcheck",
                    researchOutput,
                    null, null, null, List.of(),
                    Map.of(
                            "researchOutput", researchOutput,
                            "documentText", documentText,
                            "sources", sources));
        }
    }

    @Test
    void factCheckAdvertisesOnlyDocumentWhenBothToolsAreRegistered() {
        var search = new TavilySearchTool(RestClient.builder(), "test-key");
        var request = factCheckRequest(new ToolRegistry(List.of(search, new DocumentTool())));
        assertThat(request.prompt().lines().toList()).anyMatch(line -> line.startsWith("document:"));
        assertThat(request.prompt())
                .doesNotContain(search.name(), search.description());
        assertThat(request.tools()).extracting(tool -> tool.name()).containsExactly("document");
    }

    @Test
    void factCheckAdvertisesNoToolsWhenOnlyTavilyIsRegistered() {
        var search = new TavilySearchTool(RestClient.builder(), "test-key");
        var request = factCheckRequest(new ToolRegistry(List.of(search)));
        assertThat(request.prompt()).contains("No tools available for this stage.")
                .doesNotContain(search.name(), search.description());
        assertThat(request.tools()).isEmpty();
    }

    private ChatModelRequest factCheckRequest(ToolRegistry registry) {
        var templates = new PromptTemplateService(new ClasspathPromptRepository(new DefaultResourceLoader()));
        var loop = new AgentToolLoopService(registry, new ToolExecutionService(registry, new NoOpStore()), 3);
        ChatModel model = mock(ChatModel.class);
        when(model.complete(any(ChatModelRequest.class))).thenReturn(ChatModelResponse.finalAnswer("SUPPORTED: Claim"));
        var agent = new FactCheckAgentDefinition(templates, name -> model, registry, loop);
        agent.execute(new AgentExecutionContext(UUID.randomUUID(), UUID.randomUUID(), "FACT_CHECK",
                "Verify news", null, null, null, List.of(), Map.of("researchOutput", "Claim")));
        var captured = org.mockito.ArgumentCaptor.forClass(ChatModelRequest.class);
        verify(model).complete(captured.capture());
        return captured.getValue();
    }

    //Fakes
    /**
     * Returns a fixed final answer immediately — no tool calls, fully deterministic.
     */
    private static class ScriptedModel implements ChatModel {

        private final String answer;

        ScriptedModel() {
            this("Fact-check complete.");
        }

        ScriptedModel(String answer) {
            this.answer = answer;
        }

        @Override
        public String complete(String prompt) {
            return answer;
        }

        @Override
        public ChatModelResponse complete(ChatModelRequest request) {
            return ChatModelResponse.finalAnswer(answer);
        }
    }

    /** Captures the last render() call for assertion. */
    private static class StubPromptTemplateService extends PromptTemplateService {

        String capturedTemplateName;
        Map<String, Object> capturedVariables;

        StubPromptTemplateService() {
            super(promptName -> "");
        }

        @Override
        public String render(String templateName, Map<String, ?> values) {
            this.capturedTemplateName = templateName;
            this.capturedVariables = Map.copyOf(values);
            return "Stubbed prompt for " + templateName;
        }
    }

    private static class NoOpStore implements ToolExecutionStore {
        @Override
        public void save(ToolExecutionRecord execution) { }
    }
}