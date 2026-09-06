package com.signalforge.runtime.registry;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class AgentRegistry {

    private final Map<String, AgentDefinition> definitions;

    public AgentRegistry(List<AgentDefinition> definitions) {
        this.definitions = definitions.stream()
                .collect(Collectors.toUnmodifiableMap(AgentDefinition::id, Function.identity()));
    }

    public AgentDefinition getRequired(String id) {
        AgentDefinition definition = definitions.get(id);
        if (definition == null) {
            throw new AgentNotFoundException(id);
        }
        return definition;
    }

    public List<AgentDefinition> all() {
        return definitions.values().stream().toList();
    }
}
