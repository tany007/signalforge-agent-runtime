package com.signalforge.runtime.agents.writing;

import com.signalforge.runtime.agents.support.AgentPromptValues;
import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.execution.AgentToolLoopService;
import com.signalforge.runtime.llm.*;
import com.signalforge.runtime.prompt.PromptTemplateService;
import com.signalforge.runtime.registry.WorkflowStage;
import com.signalforge.runtime.store.ToolExecutionRecord;
import com.signalforge.runtime.store.ToolExecutionStore;
import com.signalforge.runtime.tools.ToolRegistry;
import com.signalforge.runtime.tools.impl.DocumentTool;
import com.signalforge.runtime.tools.service.ToolExecutionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class WritingAgentDefinitionTests {

    @Mock
    private PromptTemplateService prompts;

    @Mock
    private ChatModelFactory models;

    @Mock
    private ToolRegistry tools;

    @Mock
    private AgentToolLoopService toolLoop;

    private WritingAgentDefinition writingAgentDefinition;

    @BeforeEach
    void setUp() {
        writingAgentDefinition = new WritingAgentDefinition(
                prompts,
                models,
                tools,
                toolLoop
        );
    }

    @Test
    void testIdReturnsWriting() {
        assertThat(writingAgentDefinition.id()).isEqualTo("writing");
    }

    @Test
    void testStageReturnsWritingStage() {
        assertThat(writingAgentDefinition.stage()).isEqualTo(WorkflowStage.WRITING);
    }

    @Test
    void testDescriptionIsNotEmpty() {
        String description = writingAgentDefinition.description();
        assertThat(description)
                .isNotEmpty()
                .contains("Produces")
                .contains("publication-ready");
    }

    @Test
    void testExecuteWithValidContext() {
        AgentExecutionContext context = mock(AgentExecutionContext.class);
        ChatModel chatModel = mock(ChatModel.class);

        Map<String, Object> promptValues = new HashMap<>();
        promptValues.put("input", "Test input");
        promptValues.put("memory", "Test memory");

        when(prompts.render("writing", promptValues)).thenReturn("Rendered writing prompt");
        when(models.create("test-model")).thenReturn(chatModel);
        when(toolLoop.execute(eq(chatModel), eq("Rendered writing prompt"), eq(context)))
                .thenReturn("Writing result");

        try (var agentPromptValuesStatic = mockStatic(AgentPromptValues.class)) {
            agentPromptValuesStatic
                    .when(() -> AgentPromptValues.forContext(context, tools))
                    .thenReturn(promptValues);
            agentPromptValuesStatic
                    .when(() -> AgentPromptValues.modelName(context))
                    .thenReturn("test-model");

            String result = writingAgentDefinition.execute(context);

            assertThat(result).isEqualTo("Writing result");
            verify(prompts).render("writing", promptValues);
            verify(models).create("test-model");
            verify(toolLoop).execute(chatModel, "Rendered writing prompt", context);
        }
    }

    @Test
    void testExecuteWithNullModelName() {
        AgentExecutionContext context = mock(AgentExecutionContext.class);
        ChatModel chatModel = mock(ChatModel.class);

        Map<String, Object> promptValues = new HashMap<>();
        promptValues.put("input", "Test input");

        when(prompts.render("writing", promptValues)).thenReturn("Rendered prompt");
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

            String result = writingAgentDefinition.execute(context);

            assertThat(result).isEqualTo("Result");
            verify(models).create(null);
        }
    }

    @Test
    void testExecuteCallsToolLoop() {
        AgentExecutionContext context = mock(AgentExecutionContext.class);
        ChatModel chatModel = mock(ChatModel.class);
        Map<String, Object> promptValues = Map.of("key", "value");

        when(prompts.render("writing", promptValues)).thenReturn("Prompt");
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

            String result = writingAgentDefinition.execute(context);

            assertThat(result).isEqualTo("Tool loop result");
            verify(toolLoop).execute(chatModel, "Prompt", context);
        }
    }

    @Test
    void testExecuteUsesCorrectPromptTemplate() {
        AgentExecutionContext context = mock(AgentExecutionContext.class);
        ChatModel chatModel = mock(ChatModel.class);
        Map<String, Object> promptValues = new HashMap<>();

        when(prompts.render("writing", promptValues)).thenReturn("Rendered");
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

            writingAgentDefinition.execute(context);

            verify(prompts).render(eq("writing"), anyMap());
        }
    }

    // ── Deterministic scenario tests ─────────────────────────────────────────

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
        void writingTemplateReceivesMissionInstructionsResearchOutputAndVerifiedClaims() {
            // Arrange
            StubPromptTemplateService stubPrompts = new StubPromptTemplateService();
            WritingAgentDefinition agent = agentWith(stubPrompts, new ScriptedModel("Draft article."));
            AgentExecutionContext context = contextWith(
                    "Write a news article about climate change.",
                    "CO2 levels have risen 50% since pre-industrial times.",
                    "SUPPORTED: CO2 rise is well-documented.",
                    "IPCC Report 2023");

            // Act
            agent.execute(context);

            // Assert — writing.md receives the correct inputs
            assertThat(stubPrompts.capturedTemplateName).isEqualTo("writing");
            assertThat(stubPrompts.capturedVariables)
                    .containsEntry("input", "Write a news article about climate change.")
                    .containsEntry("researchOutput", "CO2 levels have risen 50% since pre-industrial times.")
                    .containsEntry("verifiedClaims", "SUPPORTED: CO2 rise is well-documented.")
                    .containsEntry("sources", "IPCC Report 2023");
        }

        @Test
        void modelProducesScriptedDraft() {
            // Arrange
            String expectedDraft = "Climate change threatens global ecosystems, scientists warn.";
            WritingAgentDefinition agent = agentWith(
                    new StubPromptTemplateService(), new ScriptedModel(expectedDraft));
            AgentExecutionContext context = contextWith(
                    "Write a news article about climate change.",
                    "CO2 levels have risen 50% since pre-industrial times.",
                    "SUPPORTED: CO2 rise is well-documented.",
                    "IPCC Report 2023");

            // Act
            String result = agent.execute(context);

            // Assert — the scripted model's draft is returned verbatim
            assertThat(result).isEqualTo(expectedDraft);
        }

        @Test
        void correctOutputIsReturnedFromToolLoop() {
            // Arrange
            String expectedOutput = "Final publication-ready article on space exploration.";
            WritingAgentDefinition agent = agentWith(
                    new StubPromptTemplateService(), new ScriptedModel(expectedOutput));
            AgentExecutionContext context = contextWith(
                    "Write an article about the James Webb telescope.",
                    "JWST has captured images 13 billion light-years away.",
                    "SUPPORTED: JWST imagery confirmed by NASA.",
                    "NASA Press Release 2023");

            // Act
            String result = agent.execute(context);

            // Assert
            assertThat(result).isEqualTo(expectedOutput);
        }

        // ── helpers ──────────────────────────────────────────────────────────

        private WritingAgentDefinition agentWith(
                PromptTemplateService promptTemplateService, ChatModel chatModel) {
            return new WritingAgentDefinition(
                    promptTemplateService,
                    model -> chatModel,
                    realToolRegistry,
                    realToolLoopService);
        }

        private AgentExecutionContext contextWith(
                String missionInput,
                String researchOutput,
                String verifiedClaims,
                String sources) {
            return new AgentExecutionContext(
                    UUID.randomUUID(), UUID.randomUUID(), "writing",
                    missionInput,
                    null, null, null, List.of(),
                    Map.of(
                            "researchOutput", researchOutput,
                            "verifiedClaims", verifiedClaims,
                            "sources", sources));
        }
    }

    // ── Fakes ─────────────────────────────────────────────────────────────────

    /** Returns a fixed final answer immediately — no tool calls, fully deterministic. */
    private static class ScriptedModel implements ChatModel {

        private final String answer;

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