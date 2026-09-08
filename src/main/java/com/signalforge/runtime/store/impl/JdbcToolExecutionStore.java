package com.signalforge.runtime.store.impl;

import com.signalforge.runtime.store.ToolExecutionRecord;
import com.signalforge.runtime.store.ToolExecutionStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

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
        jdbcTemplate.update("""
                MERGE INTO tool_execution (
                    tool_execution_id, agent_execution_id, mission_id, tool_name,
                    start_time, end_time, status, error_message
                ) KEY (tool_execution_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                execution.toolExecutionId().toString(),
                execution.agentExecutionId().toString(),
                execution.missionId().toString(),
                execution.toolName(),
                execution.startTime(),
                execution.endTime(),
                execution.status().name(),
                execution.error());
    }
}