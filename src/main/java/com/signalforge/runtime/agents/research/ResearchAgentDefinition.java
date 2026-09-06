package com.signalforge.runtime.agents.research;

import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.llm.ChatModelFactory;
import com.signalforge.runtime.prompt.PromptTemplateService;
import com.signalforge.runtime.registry.AgentDefinition;
import com.signalforge.runtime.registry.WorkflowStage;
import com.signalforge.runtime.tools.RuntimeTool;
import com.signalforge.runtime.tools.ToolRegistry;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.stream.Collectors;

@Component
public class ResearchAgentDefinition implements AgentDefinition {

    private final PromptTemplateService promptTemplateService;
    private final ChatModelFactory chatModelFactory;
    private final ToolRegistry toolRegistry;

    public ResearchAgentDefinition(
            PromptTemplateService promptTemplateService,
            ChatModelFactory chatModelFactory,
            ToolRegistry toolRegistry) {
        this.promptTemplateService = promptTemplateService;
        this.chatModelFactory = chatModelFactory;
        this.toolRegistry = toolRegistry;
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
    public String execute(AgentExecutionContext context) {
        String tools = toolRegistry.all().stream()
                .map(RuntimeTool::name)
                .collect(Collectors.joining(", "));
        String prompt = promptTemplateService.render("research", Map.of(
                "input", context.input() == null ? "No mission input supplied." : context.input(),
                "memory", String.valueOf(context.memory()),
                "tools", tools.isBlank() ? "No tools registered." : tools));
        Object model = context.variables().get("model");
        ChatModelFactory factory = chatModelFactory;
        return factory.create(model instanceof String value ? value : null).complete(prompt);
    }
}
