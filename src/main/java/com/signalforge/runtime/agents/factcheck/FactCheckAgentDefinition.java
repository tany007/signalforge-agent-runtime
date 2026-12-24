package com.signalforge.runtime.agents.factcheck;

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
public class FactCheckAgentDefinition implements AgentDefinition {

    private final PromptTemplateService prompts;
    private final ChatModelFactory models;
    private final ToolRegistry tools;
    private final AgentToolLoopService toolLoop;

    public FactCheckAgentDefinition(PromptTemplateService prompts, ChatModelFactory models, ToolRegistry tools, AgentToolLoopService toolLoop) {
        this.prompts = prompts;
        this.models = models;
        this.tools = tools;
        this.toolLoop = toolLoop;
    }

    @Override
    public String id() {
        return "factcheck";
    }

    @Override
    public WorkflowStage stage() {
        return WorkflowStage.FACT_CHECK;
    }

    @Override
    public String description() {
        return "Checks research claims against the supplied evidence and identifies unsupported statements.";
    }

    @Override
    public void validateInput(AgentExecutionContext context) {
        requireText(context.variables().get("researchOutput"), "researchOutput");
    }

    @Override
    public void validateOutput(String output) {
        AgentDefinition.super.validateOutput(output);
        boolean valid = output.lines().map(String::strip).filter(line -> !line.isEmpty())
                .allMatch(line -> line.matches("(SUPPORTED|CONTRADICTED|UNVERIFIABLE): .+")
                        && !line.substring(line.indexOf(':') + 1).isBlank());
        if (!valid) {
            throw new IllegalStateException("factcheck requires a labeled assessment for each finding");
        }
    }

    @Override
    public String execute(AgentExecutionContext context) {
        String prompt = prompts.render("factcheck", AgentPromptValues.forContext(context, tools));
        ChatModel model = models.create(AgentPromptValues.modelName(context));
        return toolLoop.execute(model, prompt, context);
    }
}
