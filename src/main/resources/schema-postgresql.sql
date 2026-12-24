-- schema-postgresql.sql
CREATE TABLE IF NOT EXISTS agent_execution (
    execution_id UUID PRIMARY KEY,
    mission_id UUID NOT NULL,
    workflow_id VARCHAR(255),
    stage VARCHAR(255),
    agent_name VARCHAR(255),
    model VARCHAR(255),
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP,
    input_tokens BIGINT DEFAULT 0,
    output_tokens BIGINT DEFAULT 0,
    status VARCHAR(50) NOT NULL,
    error_message TEXT
);

CREATE TABLE IF NOT EXISTS tool_execution (
    tool_execution_id UUID PRIMARY KEY,
    agent_execution_id UUID NOT NULL,
    mission_id UUID NOT NULL,
    tool_name VARCHAR(255) NOT NULL,
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP,
    status VARCHAR(50) NOT NULL,
    error TEXT,
    FOREIGN KEY (agent_execution_id) REFERENCES agent_execution(execution_id)
);

CREATE INDEX IF NOT EXISTS idx_agent_execution_mission ON agent_execution(mission_id);
CREATE INDEX IF NOT EXISTS idx_tool_execution_agent ON tool_execution(agent_execution_id);
CREATE INDEX IF NOT EXISTS idx_tool_execution_mission ON tool_execution(mission_id);
ALTER TABLE agent_execution ADD COLUMN IF NOT EXISTS provider VARCHAR(255);
ALTER TABLE agent_execution ADD COLUMN IF NOT EXISTS model_call_duration_ms BIGINT;
