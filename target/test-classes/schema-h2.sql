-- H2-compatible schema (for testing)
CREATE TABLE IF NOT EXISTS agent_execution (
    execution_id UUID PRIMARY KEY,
    mission_id UUID NOT NULL,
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
);

CREATE TABLE IF NOT EXISTS tool_execution (
    tool_execution_id UUID PRIMARY KEY,
    agent_execution_id UUID NOT NULL,
    mission_id UUID NOT NULL,
    tool_name VARCHAR(255) NOT NULL,
    start_time TIMESTAMP WITH TIME ZONE NOT NULL,
    end_time TIMESTAMP WITH TIME ZONE,
    status VARCHAR(32) NOT NULL,
    error_message VARCHAR(4000),
    FOREIGN KEY (agent_execution_id) REFERENCES agent_execution(execution_id)
);

CREATE INDEX IF NOT EXISTS idx_agent_execution_mission ON agent_execution(mission_id);
CREATE INDEX IF NOT EXISTS idx_tool_execution_agent ON tool_execution(agent_execution_id);
CREATE INDEX IF NOT EXISTS idx_tool_execution_mission ON tool_execution(mission_id);