package com.signalforge.runtime;

import com.signalforge.runtime.execution.AgentExecutionRequest;
import com.signalforge.runtime.execution.AgentExecutionResult;
import com.signalforge.runtime.execution.AgentExecutionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class AgentRuntimeApplicationTests {

    @Autowired
    private AgentExecutionService executionService;

    @Test
    void executesRegisteredAgentThroughRuntime() {
        AgentExecutionRequest request = new AgentExecutionRequest(
                UUID.randomUUID(), "research", UUID.randomUUID());

        AgentExecutionResult result = executionService.execute(request);

        assertThat(result.status().name()).isEqualTo("COMPLETED");
        assertThat(result.output()).contains("SignalForge research agent");
    }
}
