package com.signalforge.runtime.agents.research;

import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.execution.AgentToolLoopService;
import com.signalforge.runtime.llm.ChatModel;
import com.signalforge.runtime.llm.ChatModelRequest;
import com.signalforge.runtime.llm.ChatModelResponse;
import com.signalforge.runtime.llm.ToolCall;
import com.signalforge.runtime.prompt.PromptTemplateService;
import com.signalforge.runtime.registry.WorkflowStage;
import com.signalforge.runtime.store.ToolExecutionRecord;
import com.signalforge.runtime.store.ToolExecutionStore;
import com.signalforge.runtime.tools.ToolRegistry;
import com.signalforge.runtime.tools.impl.DocumentTool;
import com.signalforge.runtime.tools.service.ToolExecutionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ResearchAgentDefinitionTests {

    private ToolRegistry toolRegistry;
    private AgentToolLoopService toolLoopService;
    private ResearchAgentDefinition researchAgentDefinition;

    @BeforeEach
    void setUp() {
        toolRegistry = new ToolRegistry(List.of(new DocumentTool()));
        ToolExecutionService toolExecutionService = new ToolExecutionService(toolRegistry, new NoOpStore());
        toolLoopService = new AgentToolLoopService(toolRegistry, toolExecutionService, 5);
        researchAgentDefinition = new ResearchAgentDefinition(
                new StubPromptTemplateService(),
                model -> new ScriptedModel(),
                toolRegistry,
                toolLoopService
        );
    }

    @Test
    void testIdReturnsResearch() {
        assertThat(researchAgentDefinition.id()).isEqualTo("research");
    }

    @Test
    void testStageReturnsResearchStage() {
        assertThat(researchAgentDefinition.stage()).isEqualTo(WorkflowStage.RESEARCH);
    }

    @Test
    void testDescriptionIsNotEmpty() {
        assertThat(researchAgentDefinition.description())
                .isNotEmpty()
                .contains("Researches");
    }

    @Test
    void executeReceivesMissionInputAndDocumentText() {
        StubPromptTemplateService stubPrompts = new StubPromptTemplateService();
        researchAgentDefinition = new ResearchAgentDefinition(
                stubPrompts,
                model -> new ScriptedModel(),
                toolRegistry,
                toolLoopService
        );
        AgentExecutionContext context = contextWith("Research dark matter.", "Background document text.");

        researchAgentDefinition.execute(context);

        assertThat(stubPrompts.capturedVariables)
                .containsEntry("input", "Research dark matter.")
                .containsEntry("documentText", "Background document text.");
    }

    @Test
    void executeRendersResearchTemplate() {
        StubPromptTemplateService stubPrompts = new StubPromptTemplateService();
        researchAgentDefinition = new ResearchAgentDefinition(
                stubPrompts,
                model -> new ScriptedModel(),
                toolRegistry,
                toolLoopService
        );
        AgentExecutionContext context = contextWith("Any mission.", "Any document.");

        researchAgentDefinition.execute(context);

        assertThat(stubPrompts.capturedTemplateName).isEqualTo("research");
    }

    @Test
    void executeCallsModelGateway() {
        ScriptedModel scriptedModel = new ScriptedModel();
        researchAgentDefinition = new ResearchAgentDefinition(
                new StubPromptTemplateService(),
                model -> scriptedModel,
                toolRegistry,
                toolLoopService
        );
        AgentExecutionContext context = contextWith("Investigate climate change.", "Some document.");
        
        researchAgentDefinition.execute(context);

        assertThat(scriptedModel.requests).isNotEmpty();
    }

    @Test
    void executeInvokesDocumentToolWhenRequestedByModel() {
        ScriptedModel scriptedModel = new ScriptedModel();
        researchAgentDefinition = new ResearchAgentDefinition(
                new StubPromptTemplateService(),
                model -> scriptedModel,
                toolRegistry,
                toolLoopService
        );
        AgentExecutionContext context = contextWith("Research quantum computing.", "Quantum background.");

        researchAgentDefinition.execute(context);

        assertThat(scriptedModel.requests).hasSizeGreaterThanOrEqualTo(2);
        assertThat(scriptedModel.requests.get(1).messages())
                .extracting(com.signalforge.runtime.llm.ChatMessage::role)
                .contains("tool");
    }

    @Test
    void executeReturnsFinalResearchOutput() {
        AgentExecutionContext context = contextWith("Research space exploration.", "NASA document.");

        String result = researchAgentDefinition.execute(context);

        assertThat(result).isEqualTo("Final research output.");
    }

    // Helpers
    private static AgentExecutionContext contextWith(String input, String documentText) {
        return new AgentExecutionContext(
                UUID.randomUUID(), UUID.randomUUID(), "research",
                input,          // dedicated input field
                null, null, null, List.of(),
                Map.of("documentText", documentText));
    }

    // fakes and stubs
    /**
     * Scripted fake that first requests a document tool call, then returns a
     * deterministic final answer. Fully repeatable and provider-independent.
     */
    private static class ScriptedModel implements ChatModel {

        private final List<ChatModelRequest> requests = new ArrayList<>();

        @Override
        public String complete(String prompt) {
            return prompt;
        }

        @Override
        public ChatModelResponse complete(ChatModelRequest request) {
            requests.add(request);
            if (requests.size() == 1) {
                return ChatModelResponse.toolCall(new ToolCall("document",
                        Map.of("content", "SignalForge coordinates execution.")));
            }
            return ChatModelResponse.finalAnswer("Final research output.");
        }
    }

    /** Captures the last render() call so tests can assert on template name and variables. */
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

    /** No-op store — we do not care about persistence in these unit tests. */
    private static class NoOpStore implements ToolExecutionStore {

        @Override
        public void save(ToolExecutionRecord execution) {
            // intentionally empty
        }
    }
}