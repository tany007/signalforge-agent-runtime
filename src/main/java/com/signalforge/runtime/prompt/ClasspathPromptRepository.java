package com.signalforge.runtime.prompt;

import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Repository
public class ClasspathPromptRepository implements PromptRepository {

    private final ResourceLoader resourceLoader;

    public ClasspathPromptRepository(ResourceLoader resourceLoader) {
        this.resourceLoader = resourceLoader;
    }

    @Override
    public String load(String promptName) {
        Resource resource = resourceLoader.getResource("classpath:prompts/" + promptName + ".md");
        try (var inputStream = resource.getInputStream()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new PromptNotFoundException(promptName, exception);
        }
    }
}
