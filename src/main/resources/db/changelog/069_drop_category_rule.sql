--liquibase formatted sql

--changeset mati:069-drop-category-rule
DROP TABLE category_rule;
--rollback CREATE TABLE category_rule (id BIGINT AUTO_INCREMENT NOT NULL, workspace_id BIGINT NOT NULL, merchant_key VARCHAR(60) NOT NULL, workspace_category_id BIGINT NOT NULL, hits INT NOT NULL DEFAULT 1, created_at DATETIME NULL, updated_at DATETIME NULL, CONSTRAINT pk_category_rule PRIMARY KEY (id), CONSTRAINT uc_category_rule_workspace_key UNIQUE (workspace_id, merchant_key), CONSTRAINT fk_category_rule_workspace_category FOREIGN KEY (workspace_category_id) REFERENCES workspace_categories (id) ON DELETE CASCADE);
