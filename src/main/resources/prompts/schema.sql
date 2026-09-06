CREATE TABLE IF NOT EXISTS agent_execution (
    execution_id VARCHAR(36) PRIMARY KEY,
    mission_id VARCHAR(36) NOT NULL,
    workflow_id VARCHAR(255),
    stage VARCHAR(100) NOT NULL,
    agent_name VARCHAR(255) NOT NULL,
    model VARCHAR(255),
    start_time TIMESTAMP WITH TIME ZONE NOT NULL,
    end_time TIMESTAMP WITH TIME ZONE,
    input_tokens BIGINT NOT NULL,
    output_tokens BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    error_message VARCHAR(4000)
);