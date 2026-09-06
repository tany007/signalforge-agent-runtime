package com.signalforge.runtime;

import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.memory.RuntimeMemory;
import com.signalforge.runtime.memory.RuntimeMemoryService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class MemoryServiceTests {

    @Autowired
    private RuntimeMemoryService memoryService;

    @Test
    void storesConversationAndMissionMemory() {
        AgentExecutionContext context = new AgentExecutionContext(
                UUID.randomUUID(), UUID.randomUUID(), "research",
                null, null, null, List.of(), Map.of());

        memoryService.saveExecutionOutput(context, "research result");

        RuntimeMemory memory = memoryService.load(context);
        assertThat(memory.conversation()).isEqualTo(List.of("research result"));
        assertThat(memory.mission()).isEqualTo("research result");
    }
}
