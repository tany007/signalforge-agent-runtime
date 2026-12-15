package com.signalforge.runtime.registry;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class AgentRegistry {

    private final Map<String, AgentDefinition> definitions;
    private final Map<String, AgentDefinition> definitionsByNormalizedId;
    private final Map<WorkflowStage, List<AgentDefinition>> definitionsByStage;

    public AgentRegistry(List<AgentDefinition> definitions) {
        this.definitions = definitions.stream()
                .collect(Collectors.toUnmodifiableMap(AgentDefinition::id, Function.identity()));
        this.definitionsByNormalizedId = definitions.stream()
                .collect(Collectors.toUnmodifiableMap(
                        definition -> normalize(definition.id()), Function.identity()));
        this.definitionsByStage = definitions.stream()
                .collect(Collectors.groupingBy(AgentDefinition::stage));
    }

    public AgentDefinition getRequired(String selector) {
        AgentDefinition definition = definitions.get(selector);
        if (definition == null) {
            definition = definitionsByNormalizedId.get(normalize(selector));
        }
        if (definition == null) {
            definition = resolveByStage(selector);
        }
        if (definition == null) {
            throw new AgentNotFoundException(selector);
        }
        return definition;
    }

    public List<AgentDefinition> all() {
        return definitions.values().stream().toList();
    }

    private AgentDefinition resolveByStage(String selector) {
        try {
            WorkflowStage stage = WorkflowStage.valueOf(normalize(selector));
            List<AgentDefinition> definitions = definitionsByStage.getOrDefault(stage, List.of());
            return definitions.size() == 1 ? definitions.getFirst() : null;
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private String normalize(String value) {
        return value.toUpperCase(Locale.ROOT);
    }
}
