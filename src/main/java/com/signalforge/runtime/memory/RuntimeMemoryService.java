package com.signalforge.runtime.memory;

import com.signalforge.runtime.execution.AgentExecutionContext;
import org.springframework.stereotype.Service;

@Service
public class RuntimeMemoryService {

    private final ConversationMemoryService conversationMemory;
    private final MissionMemoryService missionMemory;

    public RuntimeMemoryService(
            ConversationMemoryService conversationMemory,
            MissionMemoryService missionMemory) {
        this.conversationMemory = conversationMemory;
        this.missionMemory = missionMemory;
    }

    public RuntimeMemory load(AgentExecutionContext context) {
        return new RuntimeMemory(
                conversationMemory.load(context),
                missionMemory.load(context));
    }
    public void saveExecutionOutput(AgentExecutionContext context, String output) {
        conversationMemory.save(context, output);
        missionMemory.save(context, output);
    }

}