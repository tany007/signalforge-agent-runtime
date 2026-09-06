package com.signalforge.runtime.memory.impl;

import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.memory.MissionMemoryService;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class InMemoryMissionMemoryService implements MissionMemoryService {

    private final ConcurrentHashMap<UUID, Object> missions = new ConcurrentHashMap<>();

    @Override
    public Object load(AgentExecutionContext context) {
        return missions.get(context.missionId());
    }

    @Override
    public void save(AgentExecutionContext context, Object memory) {
        missions.put(context.missionId(), memory);
    }
}
