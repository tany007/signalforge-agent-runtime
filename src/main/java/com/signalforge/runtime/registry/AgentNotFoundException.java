package com.signalforge.runtime.registry;

public class AgentNotFoundException extends RuntimeException {

    public AgentNotFoundException(String agentId) {
        super("No agent is registered with id: " + agentId);
    }
}
