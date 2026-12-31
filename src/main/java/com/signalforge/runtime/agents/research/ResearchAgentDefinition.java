package com.signalforge.runtime.agents.research;

import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.execution.AgentToolLoopService;
import com.signalforge.runtime.llm.ChatModel;
import com.signalforge.runtime.llm.ChatModelFactory;
import com.signalforge.runtime.prompt.PromptTemplateService;
import com.signalforge.runtime.registry.AgentDefinition;
import com.signalforge.runtime.registry.WorkflowStage;
import com.signalforge.runtime.tools.ToolRegistry;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ResearchAgentDefinition implements AgentDefinition {

    private final PromptTemplateService promptTemplateService;
    private final ChatModelFactory chatModelFactory;
    private final ToolRegistry toolRegistry;
    private final AgentToolLoopService toolLoopService;

    public ResearchAgentDefinition(
            PromptTemplateService promptTemplateService,
            ChatModelFactory chatModelFactory,
            ToolRegistry toolRegistry,
            AgentToolLoopService toolLoopService) {
        this.promptTemplateService = promptTemplateService;
        this.chatModelFactory = chatModelFactory;
        this.toolRegistry = toolRegistry;
        this.toolLoopService = toolLoopService;
    }

    @Override
    public String id() {
        return "research";
    }

    @Override
    public WorkflowStage stage() {
        return WorkflowStage.RESEARCH;
    }

    @Override
    public String description() {
        return "Researches a mission using the runtime's configured tools and model gateway.";
    }

    @Override
    public void validateInput(AgentExecutionContext context) {
        requireText(context.input(), "input");
    }

    @Override
    public String execute(AgentExecutionContext context) {
        Object documentText = context.variables().get("documentText");
        boolean hasDocument = documentText instanceof String value && !value.isBlank();
        String tools = toolRegistry.all().stream()
                .filter(tool -> hasDocument != tool.name().equals("tavily_search"))
                .map(tool -> tool.name() + ": " + tool.description())
                .collect(java.util.stream.Collectors.joining("\n"));
        String prompt = promptTemplateService.render("research", Map.of(
                "input", context.input() == null ? "No mission input supplied." : context.input(),
                "memory", hasDocument ? String.valueOf(context.memory()) : "Omitted for public search.",
                "documentText", !hasDocument ? "No document supplied." : documentText,
                "tools", tools.isBlank() ? "No tools registered." : tools));
        Object model = context.variables().get("model");
        ChatModel chatModel = chatModelFactory.create(model instanceof String value ? value : null);
        return toolLoopService.execute(chatModel, prompt, context);
    }
}
