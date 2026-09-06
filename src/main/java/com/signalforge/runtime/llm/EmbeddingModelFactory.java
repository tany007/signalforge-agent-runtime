package com.signalforge.runtime.llm;

public interface EmbeddingModelFactory {

    EmbeddingModel create(String model);
}
