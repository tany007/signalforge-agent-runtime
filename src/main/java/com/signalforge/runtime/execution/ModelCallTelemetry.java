package com.signalforge.runtime.execution;

import com.signalforge.runtime.llm.ChatModel;
import com.signalforge.runtime.llm.ChatModelRequest;
import com.signalforge.runtime.llm.ChatModelResponse;

import java.util.concurrent.TimeUnit;

/** Totals for one agent execution, including all model turns in its tool loop. */
public final class ModelCallTelemetry {
    private String provider;
    private String model;
    private long inputTokens;
    private long outputTokens;
    private long elapsedNanos;

    public ChatModelResponse complete(ChatModel client, ChatModelRequest request) {
        provider = client.provider();
        if (model == null) {
            model = client.modelName();
        }
        long start = System.nanoTime();
        try {
            ChatModelResponse response = client.complete(request);
            if (response.model() != null) {
                model = response.model();
            }
            inputTokens += response.inputTokens();
            outputTokens += response.outputTokens();
            return response;
        } finally {
            elapsedNanos += System.nanoTime() - start;
        }
    }

    public String provider() { return provider; }
    public String model() { return model; }
    public long inputTokens() { return inputTokens; }
    public long outputTokens() { return outputTokens; }
    public long durationMs() { return TimeUnit.NANOSECONDS.toMillis(elapsedNanos); }
}
