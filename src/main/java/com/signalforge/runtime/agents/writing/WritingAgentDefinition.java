package com.signalforge.runtime.agents.writing;

import com.signalforge.runtime.agents.support.AgentPromptValues;
import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.execution.AgentToolLoopService;
import com.signalforge.runtime.llm.ChatModel;
import com.signalforge.runtime.llm.ChatModelFactory;
import com.signalforge.runtime.prompt.PromptTemplateService;
import com.signalforge.runtime.registry.AgentDefinition;
import com.signalforge.runtime.registry.WorkflowStage;
import com.signalforge.runtime.tools.ToolRegistry;
import org.springframework.stereotype.Component;

@Component
public class WritingAgentDefinition implements AgentDefinition {

    private final PromptTemplateService prompts;
    private final ChatModelFactory models;
    private final ToolRegistry tools;
    private final AgentToolLoopService toolLoop;

    public WritingAgentDefinition(PromptTemplateService prompts, ChatModelFactory models, ToolRegistry tools, AgentToolLoopService toolLoop) {
        this.prompts = prompts;
        this.models = models;
        this.tools = tools;
        this.toolLoop = toolLoop;
    }

    @Override
    public String id() {
        return "writing";
    }

    @Override
    public WorkflowStage stage() {
        return WorkflowStage.WRITING;
    }

    @Override
    public String description() {
        return "Produces a clear, publication-ready draft from verified research and mission requirements.";
    }


    @Override
    public void validateInput(AgentExecutionContext context) {
        requireText(context.variables().get("researchOutput"), "researchOutput");
        requireText(context.variables().get("verifiedClaims"), "verifiedClaims");
    }

    @Override
    public String execute(AgentExecutionContext context) {
        String prompt = prompts.render("writing", AgentPromptValues.forContext(context, tools));
        ChatModel model = models.create(AgentPromptValues.modelName(context));
        return toolLoop.execute(model, prompt, context);
    }
}
