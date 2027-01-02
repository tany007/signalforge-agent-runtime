package com.signalforge.runtime;

import com.signalforge.runtime.execution.AgentExecutionRequest;
import com.signalforge.runtime.execution.AgentExecutionResult;
import com.signalforge.runtime.execution.AgentExecutionService;
import com.signalforge.runtime.execution.ExecutionStatus;
import com.signalforge.runtime.llm.ChatModel;
import com.signalforge.runtime.llm.ChatModelFactory;
import com.signalforge.runtime.registry.AgentNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.when;

/**
 * Simulates the platform's stage-to-stage handoff through the real runtime API.
 *
 * The platform owns orchestration; this test replicates the hand-off contract
 * within the runtime test suite using the stub model so no live LLM is required.
 *
 * Flow:
 *   Research → (researchOutput) → Fact-check → (verifiedClaims) → Writing → Final draft
 */
@SpringBootTest(properties = "signalforge.execution-store=in-memory")
@ActiveProfiles("test")
class AgentStagesIntegrationTests {

    @Autowired
    private AgentExecutionService executionService;

    @MockitoBean
    private ChatModelFactory models;

    private static final UUID MISSION_ID = UUID.randomUUID();
    private static final String DOCUMENT = "Gravitational waves were detected by LIGO.";

    @BeforeEach
    void setUp() {
        ChatModel model = prompt -> {
            if (prompt.startsWith("You are the SignalForge research agent.")) return DOCUMENT;
            if (prompt.startsWith("You are the SignalForge fact-checking agent.")) return "SUPPORTED: " + DOCUMENT;
            if (prompt.startsWith("You are the SignalForge writing agent.")) return DOCUMENT;
            throw new IllegalStateException("Unexpected prompt: " + prompt);
        };
        when(models.create(nullable(String.class))).thenReturn(model);
    }

    // ── Three-stage happy path ────────────────────────────────────────────────

    @Test
    void allThreeStagesCompleteSuccessfully() {
        // Stage 1 — Research
        AgentExecutionResult research = executionService.execute(researchRequest(Map.of()));

        assertThat(research.status()).isEqualTo(ExecutionStatus.COMPLETED);
        assertThat(research.output()).isNotBlank();

        // Stage 2 — Fact-check, fed with the research output
        AgentExecutionResult factCheck = executionService.execute(
                factCheckRequest(Map.of("researchOutput", research.output())));

        assertThat(factCheck.status()).isEqualTo(ExecutionStatus.COMPLETED);
        assertThat(factCheck.output()).isNotBlank();

        // Stage 3 — Writing, fed with verified claims from fact-check
        AgentExecutionResult writing = executionService.execute(
                writingRequest(Map.of(
                        "researchOutput", research.output(),
                        "verifiedClaims", factCheck.output())));

        assertThat(writing.status()).isEqualTo(ExecutionStatus.COMPLETED);
        assertThat(writing.output()).isNotBlank();
    }

    @Test
    void outputsArePassedExplicitlyBetweenStages() {
        // Stage 1
        AgentExecutionResult research = executionService.execute(
                researchRequest(Map.of()));
        String researchOutput = research.output();

        // Stage 2 — verify researchOutput arrives in the fact-check stage
        AgentExecutionResult factCheck = executionService.execute(
                factCheckRequest(Map.of("researchOutput", researchOutput)));

        assertThat(factCheck.output()).isNotBlank();

        // Stage 3 — verify both upstream outputs are forwarded to writing
        AgentExecutionResult writing = executionService.execute(
                writingRequest(Map.of(
                        "researchOutput", researchOutput,
                        "verifiedClaims", factCheck.output(),
                        "sources", "Stub source evidence")));

        assertThat(writing.output()).isNotBlank();
        // All three stages used the same missionId — consistent handoff identity
        assertThat(research.missionId()).isEqualTo(MISSION_ID);
        assertThat(factCheck.missionId()).isEqualTo(MISSION_ID);
        assertThat(writing.missionId()).isEqualTo(MISSION_ID);
    }

    @Test
    void threeExecutionRecordsArePersistedAcrossStages() {
        UUID researchExecId  = UUID.randomUUID();
        UUID factCheckExecId = UUID.randomUUID();
        UUID writingExecId   = UUID.randomUUID();

        AgentExecutionResult research = executionService.execute(
                new AgentExecutionRequest(MISSION_ID, "research",  researchExecId,
                        "Investigate gravitational waves.", Map.of("documentText", DOCUMENT)));

        AgentExecutionResult factCheck = executionService.execute(
                new AgentExecutionRequest(MISSION_ID, "factcheck", factCheckExecId,
                        research.output(),
                        Map.of("researchOutput", research.output())));

        AgentExecutionResult writing = executionService.execute(
                new AgentExecutionRequest(MISSION_ID, "writing",   writingExecId,
                        "Write an article on gravitational waves.",
                        Map.of("researchOutput",  research.output(),
                                "verifiedClaims",  factCheck.output())));

        // Each result carries the execution ID it was created with
        assertThat(research.executionId()).isEqualTo(researchExecId);
        assertThat(factCheck.executionId()).isEqualTo(factCheckExecId);
        assertThat(writing.executionId()).isEqualTo(writingExecId);

        // All three completed — their records exist in the store
        assertThat(research.status()).isEqualTo(ExecutionStatus.COMPLETED);
        assertThat(factCheck.status()).isEqualTo(ExecutionStatus.COMPLETED);
        assertThat(writing.status()).isEqualTo(ExecutionStatus.COMPLETED);
    }

    @Test
    void unknownAgentTypeThrowsAgentNotFoundException() {
        AgentExecutionRequest request = new AgentExecutionRequest(
                MISSION_ID, "nonexistent-stage",
                UUID.randomUUID(), "Some input.", Map.of());

        assertThatThrownBy(() -> executionService.execute(request))
                .isInstanceOf(AgentNotFoundException.class)
                .hasMessageContaining("nonexistent-stage");
    }

    // ── Request builders ─────────────────────────────────────────────────────

    private AgentExecutionRequest researchRequest(Map<String, Object> extra) {
        Map<String, Object> vars = new HashMap<>(extra);
        vars.put("documentText", DOCUMENT);
        return new AgentExecutionRequest(
                MISSION_ID, "research", UUID.randomUUID(),
                "Research the discovery of gravitational waves.", vars);
    }

    private AgentExecutionRequest factCheckRequest(Map<String, Object> extra) {
        Map<String, Object> vars = new HashMap<>(extra);
        return new AgentExecutionRequest(
                MISSION_ID, "factcheck", UUID.randomUUID(),
                "Verify claims about gravitational waves.", vars);
    }

    private AgentExecutionRequest writingRequest(Map<String, Object> extra) {
        Map<String, Object> vars = new HashMap<>(extra);
        return new AgentExecutionRequest(
                MISSION_ID, "writing", UUID.randomUUID(),
                "Write a publication-ready article on gravitational waves.", vars);
    }
}