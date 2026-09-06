package com.signalforge.runtime.api;

import com.signalforge.runtime.execution.AgentExecutionRequest;
import com.signalforge.runtime.execution.AgentExecutionResult;
import com.signalforge.runtime.execution.AgentExecutionService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/agents")
public class AgentController {

    private final AgentExecutionService executionService;

    public AgentController(AgentExecutionService executionService) {
        this.executionService = executionService;
    }

    @PostMapping("/execute")
    public ResponseEntity<AgentExecutionResponse> execute(
            @Valid @RequestBody AgentExecutionRequest request) {
        AgentExecutionResult result = executionService.execute(request);
        return ResponseEntity.ok(AgentExecutionResponse.from(result));
    }
}
