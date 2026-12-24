package com.signalforge.runtime;

import com.signalforge.runtime.execution.ExecutionStatus;
import com.signalforge.runtime.store.AgentExecutionRecord;
import com.signalforge.runtime.store.ExecutionStore;
import com.signalforge.runtime.store.impl.JdbcExecutionStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatCode;

@SpringBootTest(properties = {
        "signalforge.execution-store=jdbc",
        "spring.datasource.url=jdbc:h2:mem:jdbc-execution-store-test;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.sql.init.mode=never"
})
class JdbcExecutionStoreTests {

    @Autowired
    private ExecutionStore executionStore;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void createSchema() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS agent_execution (
                    execution_id VARCHAR(36) PRIMARY KEY,
                    mission_id VARCHAR(36) NOT NULL,
                    workflow_id VARCHAR(255),
                    stage VARCHAR(100) NOT NULL,
                    agent_name VARCHAR(255) NOT NULL,
                    model VARCHAR(255),
                    provider VARCHAR(255),
                    model_call_duration_ms BIGINT,
                    start_time TIMESTAMP NOT NULL,
                    end_time TIMESTAMP,
                    input_tokens BIGINT NOT NULL,
                    output_tokens BIGINT NOT NULL,
                    status VARCHAR(32) NOT NULL,
                    error_message VARCHAR(4000)
                )
                """);
    }

    @Test
    void selectsJdbcExecutionStoreWhenConfigured() {
        assertThat(executionStore).isInstanceOf(JdbcExecutionStore.class);

        AgentExecutionRecord record = new AgentExecutionRecord(
                UUID.randomUUID(),
                UUID.randomUUID(),
                null,
                "RESEARCH",
                "research",
                "stub",
                Instant.now(),
                Instant.now(),
                0,
                0,
                ExecutionStatus.COMPLETED,
                null, "stub", 17);

        assertThatCode(() -> executionStore.save(record))
                .doesNotThrowAnyException();
        executionStore.save(record);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT model_call_duration_ms FROM agent_execution WHERE execution_id = ?",
                Long.class, record.executionId().toString())).isEqualTo(17L);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT provider FROM agent_execution WHERE execution_id = ?",
                String.class, record.executionId().toString())).isEqualTo("stub");
    }
}




