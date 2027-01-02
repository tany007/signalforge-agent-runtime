package com.signalforge.runtime.agents;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.signalforge.runtime.execution.ExecutionStatus;
import com.signalforge.runtime.llm.ChatModel;
import com.signalforge.runtime.llm.ChatModelFactory;
import com.signalforge.runtime.store.AgentExecutionRecord;
import com.signalforge.runtime.store.ExecutionStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "signalforge.execution-store=in-memory",
        "signalforge.llm.provider=stub",
        "signalforge.llm.api-key="
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AgentStagesIntegrationTests {

    private static final String RESEARCH = "Research finding: SignalForge coordinates agents.";
    private static final String FACT_CHECK = "SUPPORTED: SignalForge coordinates agents.";
    private static final String DRAFT = "SignalForge coordinates agents across workflow stages.";
    private static final String SOURCE = "Source: SignalForge architecture document.";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @MockitoBean private ChatModelFactory models;
    @MockitoBean private ExecutionStore store;
    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean
    private com.signalforge.runtime.memory.RuntimeMemoryService memory;

    private final List<String> prompts = new ArrayList<>();
    private final Map<UUID, AgentExecutionRecord> records = new HashMap<>();
    private final List<AgentExecutionRecord> history = new ArrayList<>();
    private boolean failFactCheck;
    private String factCheckOutput = FACT_CHECK;

    @BeforeEach
    void setUp() {
        prompts.clear();
        records.clear();
        history.clear();
        failFactCheck = false;
        ChatModel scripted = prompt -> {
            prompts.add(prompt);
            if (prompt.startsWith("You are the SignalForge research agent.")) {
                return RESEARCH;
            }
            if (prompt.startsWith("You are the SignalForge fact-checking agent.")) {
                if (failFactCheck) {
                    throw new IllegalStateException("scripted model failure");
                }
                return factCheckOutput;
            }
            if (prompt.startsWith("You are the SignalForge writing agent.")) {
                return DRAFT;
            }
            throw new IllegalStateException("Unexpected prompt: " + prompt);
        };
        when(models.create(any())).thenReturn(scripted);
        // The default model name is null when the request does not specify one.
        when(models.create(null)).thenReturn(scripted);
        doAnswer(invocation -> {
            AgentExecutionRecord record = invocation.getArgument(0);
            records.put(record.executionId(), record);
            history.add(record);
            return null;
        }).when(store).save(any());
    }

    @Test
    void stagesPassOutputsThroughHttpAndRecordTheirLifecycles() throws Exception {
        UUID missionId = UUID.randomUUID();
        UUID researchId = UUID.randomUUID();
        UUID factCheckId = UUID.randomUUID();
        UUID writingId = UUID.randomUUID();

        execute(missionId, researchId, "research", "Research SignalForge",
                Map.of("documentText", SOURCE), RESEARCH);
        execute(missionId, factCheckId, "factcheck", "Verify findings",
                Map.of("researchOutput", RESEARCH, "sources", SOURCE), FACT_CHECK);
        execute(missionId, writingId, "writing", "Write a draft",
                Map.of("researchOutput", RESEARCH, "verifiedClaims", FACT_CHECK, "sources", SOURCE), DRAFT);

        assertThat(prompts).hasSize(3);
        assertThat(prompts.get(0)).contains("Research SignalForge", SOURCE);
        assertThat(prompts.get(1)).contains("Verify findings", RESEARCH, SOURCE);
        assertThat(prompts.get(2)).contains("Write a draft", RESEARCH, FACT_CHECK, SOURCE);

        assertThat(records).containsOnlyKeys(researchId, factCheckId, writingId);
        assertCompleted(records.get(researchId), missionId, "RESEARCH", "research");
        assertCompleted(records.get(factCheckId), missionId, "FACT_CHECK", "factcheck");
        assertCompleted(records.get(writingId), missionId, "WRITING", "writing");
        assertThat(history).extracting(AgentExecutionRecord::status)
                .containsExactly(ExecutionStatus.STARTED, ExecutionStatus.COMPLETED,
                        ExecutionStatus.STARTED, ExecutionStatus.COMPLETED,
                        ExecutionStatus.STARTED, ExecutionStatus.COMPLETED);
    }

    @Test
    void invalidFactCheckOutputFailsExecutionBeforeSavingMemory() {
        UUID executionId = UUID.randomUUID();
        factCheckOutput = "UNSUPPORTED: The budget is unknown.";
        assertThatThrownBy(() -> mvc.perform(post("/agents/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "missionId", UUID.randomUUID(), "executionId", executionId,
                                "agentType", "factcheck", "input", "Verify findings",
                                "variables", Map.of("researchOutput", RESEARCH))))))
                .hasRootCauseMessage("factcheck requires a labeled assessment for each finding");

        assertThat(prompts).singleElement().asString().contains(RESEARCH);
        assertThat(records).containsOnlyKeys(executionId);
        assertThat(records.get(executionId).error()).contains("labeled assessment");
        assertThat(history).extracting(AgentExecutionRecord::status)
                .containsExactly(ExecutionStatus.STARTED, ExecutionStatus.FAILED);
        org.mockito.Mockito.verify(memory).load(any());
        org.mockito.Mockito.verify(memory, org.mockito.Mockito.never()).saveExecutionOutput(any(), any());
    }

    @Test
    void modelFailureRecordsFailedExecution() throws Exception {
        failFactCheck = true;
        UUID missionId = UUID.randomUUID();
        UUID executionId = UUID.randomUUID();
        // Unhandled model exceptions propagate through MockMvc as a servlet exception.
        assertThatThrownBy(() -> mvc.perform(post("/agents/execute")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                        "missionId", missionId, "executionId", executionId,
                        "agentType", "factcheck", "input", "Verify findings",
                        "variables", Map.of("researchOutput", RESEARCH))))))
                .hasRootCauseMessage("scripted model failure");

        assertThat(records).containsOnlyKeys(executionId);
        AgentExecutionRecord failed = records.get(executionId);
        assertThat(failed.missionId()).isEqualTo(missionId);
        assertThat(failed.stage()).isEqualTo("FACT_CHECK");
        assertThat(failed.status()).isEqualTo(ExecutionStatus.FAILED);
        assertThat(failed.error()).isEqualTo("scripted model failure");
        assertThat(failed.endTime()).isNotNull();
        assertThat(history).extracting(AgentExecutionRecord::status)
                .containsExactly(ExecutionStatus.STARTED, ExecutionStatus.FAILED);
    }

    @Test
    void writingWithoutVerifiedClaimsFailsBeforeModelOrMemoryAccess() throws Exception {
        UUID executionId = UUID.randomUUID();
        mvc.perform(post("/agents/execute")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of(
                        "missionId", UUID.randomUUID(), "executionId", executionId,
                        "agentType", "writing", "input", "Write a draft",
                        "variables", Map.of("researchOutput", RESEARCH)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("writing requires nonblank verifiedClaims"));
        assertThat(history).extracting(AgentExecutionRecord::status)
                .containsExactly(ExecutionStatus.STARTED, ExecutionStatus.FAILED);
        assertThat(records.get(executionId).error()).contains("verifiedClaims");
        assertThat(prompts).isEmpty();
        org.mockito.Mockito.verifyNoInteractions(memory, models);
    }

    private void execute(UUID missionId, UUID executionId, String agentType, String input,
                         Map<String, Object> variables, String output) throws Exception {
        mvc.perform(post("/agents/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of(
                                "missionId", missionId, "executionId", executionId,
                                "agentType", agentType, "input", input, "variables", variables))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.missionId").value(missionId.toString()))
                .andExpect(jsonPath("$.executionId").value(executionId.toString()))
                .andExpect(jsonPath("$.agentType").value(agentType))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.output").value(output));
    }

    private void assertCompleted(AgentExecutionRecord record, UUID missionId, String stage, String agent) {
        assertThat(record.missionId()).isEqualTo(missionId);
        assertThat(record.stage()).isEqualTo(stage);
        assertThat(record.agentName()).isEqualTo(agent);
        assertThat(record.status()).isEqualTo(ExecutionStatus.COMPLETED);
        assertThat(record.startTime()).isNotNull();
        assertThat(record.endTime()).isAfterOrEqualTo(record.startTime());
        assertThat(record.error()).isNull();
    }
}
