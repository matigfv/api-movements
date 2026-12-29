--liquibase formatted sql

--changeset mati:068-create-keep-connections
CREATE TABLE keep_connections (
    workspace_id BIGINT       NOT NULL PRIMARY KEY,
    api_key      VARCHAR(512) NOT NULL,
    created_by   BIGINT       NOT NULL,
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
--rollback DROP TABLE keep_connections;
