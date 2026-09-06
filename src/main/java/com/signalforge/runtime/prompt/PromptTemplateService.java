package com.signalforge.runtime.prompt;

import org.springframework.stereotype.Service;

@Service
public class PromptTemplateService {

    private final PromptRepository promptRepository;

    public PromptTemplateService(PromptRepository promptRepository) {
        this.promptRepository = promptRepository;
    }

    public String load(String promptName) {
        return promptRepository.load(promptName);
    }
}
