package com.signalforge.runtime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "signalforge.execution-store=in-memory")
@AutoConfigureMockMvc
class AgentExecutionApiTests {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void executesResearchAgentEndToEnd() throws Exception {
        UUID missionId = UUID.randomUUID();
        UUID executionId = UUID.randomUUID();
        String request = """
                {
                  "missionId": "%s",
                  "agentType": "research",
                  "executionId": "%s",
                  "input": "Find orchestration evidence"
                }
                """.formatted(missionId, executionId);

        mockMvc.perform(post("/agents/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.missionId").value(missionId.toString()))
                .andExpect(jsonPath("$.agentType").value("research"))
                .andExpect(jsonPath("$.executionId").value(executionId.toString()))
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.output").value(org.hamcrest.Matchers.containsString(
                        "Find orchestration evidence")));
    }

    @Test
    void returnsNotFoundForUnknownAgent() throws Exception {
        String request = """
                {
                  "missionId": "%s",
                  "agentType": "unknown",
                  "executionId": "%s"
                }
                """.formatted(UUID.randomUUID(), UUID.randomUUID());

        mockMvc.perform(post("/agents/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isNotFound());
    }

    @Test
    void acceptsPlatformWorkflowStageSelector() throws Exception {
        UUID missionId = UUID.randomUUID();
        UUID executionId = UUID.randomUUID();
        String request = """
                {
                  "missionId": "%s",
                  "agentType": "RESEARCH",
                  "executionId": "%s",
                  "input": "platform contract check"
                }
                """.formatted(missionId, executionId);

        mockMvc.perform(post("/agents/execute")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.agentType").value("RESEARCH"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));
    }
}
