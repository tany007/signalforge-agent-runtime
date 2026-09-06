package com.signalforge.runtime.prompt;

import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class PromptTemplateService {

    private final PromptRepository promptRepository;

    public PromptTemplateService(PromptRepository promptRepository) {
        this.promptRepository = promptRepository;
    }

    public String load(String promptName) {
        return promptRepository.load(promptName);
    }

    public String render(String promptName, Map<String, ?> values) {
        String template = load(promptName);
        String rendered = template;
        for (Map.Entry<String, ?> entry : values.entrySet()) {
            rendered = rendered.replace("{{" + entry.getKey() + "}}", String.valueOf(entry.getValue()));
        }
        return rendered;
    }
}
