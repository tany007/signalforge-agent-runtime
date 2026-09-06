package com.signalforge.runtime.agents.research;

import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.prompt.PromptTemplateService;
import com.signalforge.runtime.registry.AgentDefinition;
import com.signalforge.runtime.registry.WorkflowStage;
import org.springframework.stereotype.Component;

@Component
public class ResearchAgentDefinition implements AgentDefinition {

    private final PromptTemplateService promptTemplateService;

    public ResearchAgentDefinition(PromptTemplateService promptTemplateService) {
        this.promptTemplateService = promptTemplateService;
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
        return promptTemplateService.load("research");
    }
}
