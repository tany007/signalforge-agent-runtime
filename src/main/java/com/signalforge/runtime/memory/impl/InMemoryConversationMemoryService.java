package com.signalforge.runtime.memory.impl;

import com.signalforge.runtime.execution.AgentExecutionContext;
import com.signalforge.runtime.memory.ConversationMemoryService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class InMemoryConversationMemoryService implements ConversationMemoryService {

    private final ConcurrentHashMap<UUID, CopyOnWriteArrayList<Object>> conversations =
            new ConcurrentHashMap<>();

    @Override
    public Object load(AgentExecutionContext context) {
        return List.copyOf(conversations.getOrDefault(
                context.missionId(), new CopyOnWriteArrayList<>()));
    }

    @Override
    public void save(AgentExecutionContext context, Object entry) {
        conversations
                .computeIfAbsent(context.missionId(), ignored -> new CopyOnWriteArrayList<>())
                .add(entry);
    }
}
