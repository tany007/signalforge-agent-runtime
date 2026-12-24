package com.signalforge.runtime.store.impl;

import com.signalforge.runtime.store.AgentExecutionRecord;
import com.signalforge.runtime.store.ExecutionStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;

@Repository
@ConditionalOnProperty(
        name = "signalforge.execution-store",
        havingValue = "jdbc")
public class JdbcExecutionStore implements ExecutionStore {

    private final JdbcTemplate jdbcTemplate;

    public JdbcExecutionStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void save(AgentExecutionRecord execution) {
        int updated = jdbcTemplate.update("""
                        UPDATE agent_execution
                        SET mission_id = ?::uuid,
                            workflow_id = ?,
                            stage = ?,
                            agent_name = ?,
                            model = ?,
                            provider = ?,
                            model_call_duration_ms = ?,
                            start_time = ?,
                            end_time = ?,
                            input_tokens = ?,
                            output_tokens = ?,
                            status = ?,
                            error_message = ?
                        WHERE execution_id = ?::uuid
                        """,
                execution.missionId().toString(),
                execution.workflowId(),
                execution.stage(),
                execution.agentName(),
                execution.model(),
                execution.provider(),
                execution.modelCallDurationMs(),
                Timestamp.from(execution.startTime()),
                execution.endTime() != null ? Timestamp.from(execution.endTime()) : null,
                execution.inputTokens(),
                execution.outputTokens(),
                execution.status().name(),
                execution.error(),
                execution.executionId().toString());

        if (updated == 0) {
            jdbcTemplate.update("""
                            INSERT INTO agent_execution (
                                execution_id,
                                mission_id,
                                workflow_id,
                                stage,
                                agent_name,
                                model,
                                provider,
                                model_call_duration_ms,
                                start_time,
                                end_time,
                                input_tokens,
                                output_tokens,
                                status,
                                error_message
                            ) VALUES (?::uuid, ?::uuid, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    execution.executionId().toString(),
                    execution.missionId().toString(),
                    execution.workflowId(),
                    execution.stage(),
                    execution.agentName(),
                    execution.model(),
                    execution.provider(),
                    execution.modelCallDurationMs(),
                    java.sql.Timestamp.from(execution.startTime()),
                    execution.endTime() != null ? java.sql.Timestamp.from(execution.endTime()) : null,
                    execution.inputTokens(),
                    execution.outputTokens(),
                    execution.status().name(),
                    execution.error());
        }
    }
}
