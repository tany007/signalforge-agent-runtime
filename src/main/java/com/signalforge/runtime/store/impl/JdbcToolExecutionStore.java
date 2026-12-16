package com.signalforge.runtime.store.impl;

import com.signalforge.runtime.store.ToolExecutionRecord;
import com.signalforge.runtime.store.ToolExecutionStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;

@Repository
@ConditionalOnProperty(
        name = "signalforge.execution-store",
        havingValue = "jdbc")
public class JdbcToolExecutionStore implements ToolExecutionStore {

    private final JdbcTemplate jdbcTemplate;

    public JdbcToolExecutionStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void save(ToolExecutionRecord execution) {
        int updated = jdbcTemplate.update("""
                        UPDATE tool_execution
                        SET agent_execution_id = ?::uuid,
                            mission_id = ?::uuid,
                            tool_name = ?,
                            start_time = ?,
                            end_time = ?,
                            status = ?,
                            error = ?
                        WHERE tool_execution_id = ?::uuid
                        """,
                execution.agentExecutionId().toString(),
                execution.missionId().toString(),
                execution.toolName(),
                Timestamp.from(execution.startTime()),
                execution.endTime() != null ? Timestamp.from(execution.endTime()) : null,
                execution.status().name(),
                execution.error(),
                execution.toolExecutionId().toString());

        if (updated == 0) {
            jdbcTemplate.update("""
                            INSERT INTO tool_execution (
                                tool_execution_id,
                                agent_execution_id,
                                mission_id,
                                tool_name,
                                start_time,
                                end_time,
                                status,
                                error
                            ) VALUES (?::uuid, ?::uuid, ?::uuid, ?, ?, ?, ?, ?)
                            """,
                    execution.toolExecutionId().toString(),
                    execution.agentExecutionId().toString(),
                    execution.missionId().toString(),
                    execution.toolName(),
                    Timestamp.from(execution.startTime()),
                    execution.endTime() != null ? Timestamp.from(execution.endTime()) : null,
                    execution.status().name(),
                    execution.error());
        }
    }
}