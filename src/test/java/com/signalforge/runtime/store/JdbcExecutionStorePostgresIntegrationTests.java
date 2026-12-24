
package com.signalforge.runtime.store;

import com.signalforge.runtime.execution.ExecutionStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
@SpringBootTest(properties = {
        "signalforge.execution-store=jdbc",
        "spring.sql.init.mode=never"
})
class JdbcExecutionStorePostgresIntegrationTests {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("testdb")
            .withUsername("testuser")
            .withPassword("testpass");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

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
                start_time TIMESTAMP WITH TIME ZONE NOT NULL,
                end_time TIMESTAMP WITH TIME ZONE,
                input_tokens BIGINT NOT NULL,
                output_tokens BIGINT NOT NULL,
                status VARCHAR(32) NOT NULL,
                error_message VARCHAR(4000)
            )
            """);
    }

    @Test
    void savesAndPersistsRecordToPostgres() {
        UUID executionId = UUID.randomUUID();
        UUID missionId = UUID.randomUUID();
        Instant startTime = Instant.now();
        Instant endTime = Instant.now();

        AgentExecutionRecord record = new AgentExecutionRecord(
                executionId,
                missionId,
                null,
                "RESEARCH",
                "research",
                "stub",
                startTime,
                endTime,
                100,
                200,
                ExecutionStatus.COMPLETED,
                null);

        executionStore.save(record);

        // Verify the record was actually persisted
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM agent_execution WHERE execution_id = ?",
                Integer.class,
                executionId.toString());

        assertThat(count).isEqualTo(1);

        // Verify the persisted values match what was saved
        AgentExecutionRecord persisted = jdbcTemplate.queryForObject(
                """
                SELECT execution_id, mission_id, workflow_id, stage, agent_name, model,
                       start_time, end_time, input_tokens, output_tokens, status, error_message
                FROM agent_execution
                WHERE execution_id = ?
                """,
                (rs, rowNum) -> new AgentExecutionRecord(
                        UUID.fromString(rs.getString("execution_id")),
                        UUID.fromString(rs.getString("mission_id")),
                        rs.getString("workflow_id"),
                        rs.getString("stage"),
                        rs.getString("agent_name"),
                        rs.getString("model"),
                        rs.getTimestamp("start_time").toInstant(),
                        rs.getTimestamp("end_time") != null ? rs.getTimestamp("end_time").toInstant() : null,
                        rs.getLong("input_tokens"),
                        rs.getLong("output_tokens"),
                        ExecutionStatus.valueOf(rs.getString("status")),
                        rs.getString("error_message")
                ),
                executionId.toString());

        assertThat(persisted).isNotNull();
        assertThat(persisted.executionId()).isEqualTo(executionId);
        assertThat(persisted.missionId()).isEqualTo(missionId);
        assertThat(persisted.stage()).isEqualTo("RESEARCH");
        assertThat(persisted.agentName()).isEqualTo("research");
        assertThat(persisted.model()).isEqualTo("stub");
        assertThat(persisted.inputTokens()).isEqualTo(100);
        assertThat(persisted.outputTokens()).isEqualTo(200);
        assertThat(persisted.status()).isEqualTo(ExecutionStatus.COMPLETED);
    }

    @Test
    void updatesExistingRecord() {
        UUID executionId = UUID.randomUUID();
        UUID missionId = UUID.randomUUID();

        // Insert initial record
        AgentExecutionRecord initialRecord = new AgentExecutionRecord(
                executionId,
                missionId,
                null,
                "RESEARCH",
                "research",
                "gpt-4",
                Instant.now(),
                null,
                50,
                100,
                ExecutionStatus.STARTED,
                null);

        executionStore.save(initialRecord);

        // Update the same record (same execution_id)
        Instant updatedEndTime = Instant.now();
        AgentExecutionRecord updatedRecord = new AgentExecutionRecord(
                executionId,
                missionId,
                null,
                "RESEARCH",
                "research",
                "gpt-4",
                initialRecord.startTime(),
                updatedEndTime,
                50,
                150,
                ExecutionStatus.COMPLETED,
                null);

        executionStore.save(updatedRecord);

        // Verify only one record exists (not duplicated)
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM agent_execution WHERE execution_id = ?",
                Integer.class,
                executionId.toString());

        assertThat(count).isEqualTo(1);

        // Verify the record was updated, not inserted
        Long outputTokens = jdbcTemplate.queryForObject(
                "SELECT output_tokens FROM agent_execution WHERE execution_id = ?",
                Long.class,
                executionId.toString());

        assertThat(outputTokens).isEqualTo(150);
    }
}