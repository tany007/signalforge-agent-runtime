package com.signalforge.runtime.api;

import com.signalforge.runtime.registry.AgentInputValidationException;
import com.signalforge.runtime.registry.AgentNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class AgentRuntimeExceptionHandler {

    @ExceptionHandler(AgentNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> handleAgentNotFound(AgentNotFoundException exception) {
        return Map.of("error", exception.getMessage());
    }

    @ExceptionHandler(AgentInputValidationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleInputValidation(AgentInputValidationException exception) {
        return Map.of("error", exception.getMessage());
    }
}
