package com.signalforge.runtime.llm;

public interface EmbeddingModel {

    float[] embed(String input);
}
