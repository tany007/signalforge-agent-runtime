package com.signalforge.runtime;

import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.execution.AgentExecutionRequest;
import com.signalforge.runtime.execution.AgentExecutionResult;
import com.signalforge.runtime.execution.AgentExecutionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@org.springframework.test.context.ActiveProfiles("test")
@SpringBootTest(properties = {
        "signalforge.execution-store=in-memory",
        "signalforge.llm.provider=stub"
})
class AgentRuntimeApplicationTests {

    @Autowired
    private AgentExecutionService executionService;

    @Test
    void executesRegisteredAgentThroughRuntime() {
        AgentExecutionRequest request = new AgentExecutionRequest(
                UUID.randomUUID(), "research", UUID.randomUUID(),
                "Find evidence about SignalForge orchestration.",
                Map.of("documentText", "SignalForge coordinates agent execution."));

        AgentExecutionResult result = executionService.execute(request);

        assertThat(result.status().name()).isEqualTo("COMPLETED");
        assertThat(result.output()).contains("SignalForge research agent");
        assertThat(result.output()).contains("Find evidence about SignalForge orchestration.");
    }

    @Test
    void stubCompletesDocumentWorkflowWithLabeledFactCheck() {
        UUID missionId = UUID.randomUUID();
        var research = executionService.execute(new AgentExecutionRequest(
                missionId, "RESEARCH", UUID.randomUUID(), "Summarize the document.",
                Map.of("documentText", "SignalForge coordinates agent execution.")));
        var factCheck = executionService.execute(new AgentExecutionRequest(
                missionId, "FACT_CHECK", UUID.randomUUID(), "Check the findings.",
                Map.of("researchOutput", research.output())));

        assertThat(factCheck.status().name()).isEqualTo("COMPLETED");
        assertThat(factCheck.output()).isEqualTo(
                "UNVERIFIABLE: Stub mode does not assess claims against evidence.");

        var writing = executionService.execute(new AgentExecutionRequest(
                missionId, "WRITING", UUID.randomUUID(), "Write a draft.",
                Map.of("researchOutput", research.output(), "verifiedClaims", factCheck.output())));
        assertThat(writing.status().name()).isEqualTo("COMPLETED");
        assertThat(writing.output()).contains(factCheck.output());
    }

    @Test
    void preservesOriginalExecutionContextConstructor() {
        AgentExecutionContext context = new AgentExecutionContext(
                UUID.randomUUID(), UUID.randomUUID(), "research",
                null, null, null, List.of(), Map.of());

        assertThat(context.input()).isNull();
    }
}
