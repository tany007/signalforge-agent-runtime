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
import static org.assertj.core.api.Assertions.within;


@Testcontainers
@SpringBootTest(properties = {
        "signalforge.execution-store=jdbc",
        "spring.sql.init.mode=never"
})
class JdbcToolExecutionStorePostgresIntegrationTests {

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
    private ToolExecutionStore toolExecutionStore;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void createSchema() {
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS tool_execution (
                    tool_execution_id VARCHAR(36) PRIMARY KEY,
                    agent_execution_id VARCHAR(36) NOT NULL,
                    mission_id VARCHAR(36) NOT NULL,
                    tool_name VARCHAR(255) NOT NULL,
                    start_time TIMESTAMP WITH TIME ZONE NOT NULL,
                    end_time TIMESTAMP WITH TIME ZONE,
                    status VARCHAR(32) NOT NULL,
                    error_message VARCHAR(4000)
                )
                """);
    }

    @Test
    void savesAndPersistsToolExecutionToPostgres() {
        UUID toolExecutionId = UUID.randomUUID();
        UUID agentExecutionId = UUID.randomUUID();
        UUID missionId = UUID.randomUUID();
        Instant startTime = Instant.now();
        Instant endTime = Instant.now();

        ToolExecutionRecord record = new ToolExecutionRecord(
                toolExecutionId,
                agentExecutionId,
                missionId,
                "document_tool",
                startTime,
                endTime,
                ExecutionStatus.COMPLETED,
                null);

        toolExecutionStore.save(record);

        // Verify the record was actually persisted
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tool_execution WHERE tool_execution_id = ?",
                Integer.class,
                toolExecutionId.toString());

        assertThat(count).isEqualTo(1);

        // Verify the persisted values match what was saved
        ToolExecutionRecord persisted = jdbcTemplate.queryForObject(
                """
                SELECT tool_execution_id, agent_execution_id, mission_id, tool_name,
                       start_time, end_time, status, error_message
                FROM tool_execution
                WHERE tool_execution_id = ?
                """,
                (rs, rowNum) -> new ToolExecutionRecord(
                        UUID.fromString(rs.getString("tool_execution_id")),
                        UUID.fromString(rs.getString("agent_execution_id")),
                        UUID.fromString(rs.getString("mission_id")),
                        rs.getString("tool_name"),
                        rs.getTimestamp("start_time").toInstant(),
                        rs.getTimestamp("end_time") != null ? rs.getTimestamp("end_time").toInstant() : null,
                        ExecutionStatus.valueOf(rs.getString("status")),
                        rs.getString("error_message")
                ),
                toolExecutionId.toString());

        assertThat(persisted).isNotNull();
        assertThat(persisted.toolExecutionId()).isEqualTo(toolExecutionId);
        assertThat(persisted.agentExecutionId()).isEqualTo(agentExecutionId);
        assertThat(persisted.missionId()).isEqualTo(missionId);
        assertThat(persisted.toolName()).isEqualTo("document_tool");
        assertThat(persisted.status()).isEqualTo(ExecutionStatus.COMPLETED);
    }

    @Test
    void savesToolExecutionWithErrorMessage() {
        UUID toolExecutionId = UUID.randomUUID();
        UUID agentExecutionId = UUID.randomUUID();
        UUID missionId = UUID.randomUUID();
        Instant startTime = Instant.now();
        Instant endTime = Instant.now();
        String errorMessage = "Tool execution failed: resource not found";

        ToolExecutionRecord record = new ToolExecutionRecord(
                toolExecutionId,
                agentExecutionId,
                missionId,
                "document_tool",
                startTime,
                endTime,
                ExecutionStatus.FAILED,
                errorMessage);

        toolExecutionStore.save(record);

        // Verify error message was persisted
        String persistedError = jdbcTemplate.queryForObject(
                "SELECT error_message FROM tool_execution WHERE tool_execution_id = ?",
                String.class,
                toolExecutionId.toString());

        assertThat(persistedError).isEqualTo(errorMessage);
    }

    @Test
    void savesToolExecutionWithNullEndTime() {
        UUID toolExecutionId = UUID.randomUUID();
        UUID agentExecutionId = UUID.randomUUID();
        UUID missionId = UUID.randomUUID();
        Instant startTime = Instant.now();

        ToolExecutionRecord record = new ToolExecutionRecord(
                toolExecutionId,
                agentExecutionId,
                missionId,
                "document_tool",
                startTime,
                null,  // Execution still in progress
                ExecutionStatus.STARTED,
                null);

        toolExecutionStore.save(record);

        // Verify null end_time is handled correctly
        ToolExecutionRecord persisted = jdbcTemplate.queryForObject(
                """
                SELECT tool_execution_id, agent_execution_id, mission_id, tool_name,
                       start_time, end_time, status, error_message
                FROM tool_execution
                WHERE tool_execution_id = ?
                """,
                (rs, rowNum) -> new ToolExecutionRecord(
                        UUID.fromString(rs.getString("tool_execution_id")),
                        UUID.fromString(rs.getString("agent_execution_id")),
                        UUID.fromString(rs.getString("mission_id")),
                        rs.getString("tool_name"),
                        rs.getTimestamp("start_time").toInstant(),
                        rs.getTimestamp("end_time") != null ? rs.getTimestamp("end_time").toInstant() : null,
                        ExecutionStatus.valueOf(rs.getString("status")),
                        rs.getString("error_message")
                ),
                toolExecutionId.toString());

        assertThat(persisted.endTime()).isNull();
        assertThat(persisted.status()).isEqualTo(ExecutionStatus.STARTED);
    }

    @Test
    void updatesToolExecutionFromStartedToCompleted() {
        UUID toolExecutionId = UUID.randomUUID();
        UUID agentExecutionId = UUID.randomUUID();
        UUID missionId = UUID.randomUUID();
        Instant startTime = Instant.now();

        // Insert initial record with STARTED status
        ToolExecutionRecord initialRecord = new ToolExecutionRecord(
                toolExecutionId,
                agentExecutionId,
                missionId,
                "document_tool",
                startTime,
                null,  // No end time yet
                ExecutionStatus.STARTED,
                null);

        toolExecutionStore.save(initialRecord);

        // Verify initial state
        Integer countAfterInsert = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tool_execution WHERE tool_execution_id = ?",
                Integer.class,
                toolExecutionId.toString());

        assertThat(countAfterInsert).isEqualTo(1);

        // Update to COMPLETED with end time
        Instant endTime = Instant.now();
        ToolExecutionRecord completedRecord = new ToolExecutionRecord(
                toolExecutionId,
                agentExecutionId,
                missionId,
                "document_tool",
                startTime,
                endTime,
                ExecutionStatus.COMPLETED,
                null);

        toolExecutionStore.save(completedRecord);

        // Verify only one record exists (not duplicated)
        Integer countAfterUpdate = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tool_execution WHERE tool_execution_id = ?",
                Integer.class,
                toolExecutionId.toString());

        assertThat(countAfterUpdate).isEqualTo(1);

        // Verify the record was updated with final values
        ToolExecutionRecord persisted = jdbcTemplate.queryForObject(
                """
                SELECT tool_execution_id, agent_execution_id, mission_id, tool_name,
                       start_time, end_time, status, error_message
                FROM tool_execution
                WHERE tool_execution_id = ?
                """,
                (rs, rowNum) -> new ToolExecutionRecord(
                        UUID.fromString(rs.getString("tool_execution_id")),
                        UUID.fromString(rs.getString("agent_execution_id")),
                        UUID.fromString(rs.getString("mission_id")),
                        rs.getString("tool_name"),
                        rs.getTimestamp("start_time").toInstant(),
                        rs.getTimestamp("end_time") != null ? rs.getTimestamp("end_time").toInstant() : null,
                        ExecutionStatus.valueOf(rs.getString("status")),
                        rs.getString("error_message")
                ),
                toolExecutionId.toString());

        assertThat(persisted.status()).isEqualTo(ExecutionStatus.COMPLETED);
        assertThat(persisted.endTime()).isNotNull();
        assertThat(persisted.startTime())
                .isCloseTo(startTime, within(1, java.time.temporal.ChronoUnit.MICROS));
    }
}