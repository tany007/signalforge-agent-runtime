package com.signalforge.runtime.store;

import com.signalforge.runtime.execution.ExecutionStatus;
import com.signalforge.runtime.store.AgentExecutionRecord;
import com.signalforge.runtime.store.ExecutionStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatCode;

@SpringBootTest(properties = {
        "signalforge.execution-store=jdbc",
        "spring.datasource.url=${POSTGRES_URL}",
        "spring.datasource.username=${POSTGRES_USERNAME}",
        "spring.datasource.password=${POSTGRES_PASSWORD}",
        "spring.sql.init.mode=never"
})
@EnabledIfEnvironmentVariable(named = "POSTGRES_URL", matches = ".+")
class JdbcExecutionStorePostgresIntegrationTests {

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
    void savesRecordToPostgres() {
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
                null);

        assertThatCode(() -> executionStore.save(record))
                .doesNotThrowAnyException();
    }
}
