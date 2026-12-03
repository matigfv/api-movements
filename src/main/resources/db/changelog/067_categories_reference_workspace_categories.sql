--liquibase formatted sql

--changeset mati:067-backfill-workspace-categories
INSERT INTO workspace_categories (workspace_id, category_id, is_active, icon_name, icon_color)
SELECT used.workspace_id, used.category_id, FALSE, 'QuestionOutlined', '#d9d9d9'
FROM (
    SELECT m.workspace_id, mc.category_id FROM movement_categories mc INNER JOIN movements m ON m.id = mc.movement_id
    UNION SELECT workspace_id, category_id FROM budget WHERE category_id IS NOT NULL
    UNION SELECT workspace_id, category_id FROM category_rule
    UNION SELECT workspace_id, category_id FROM badges WHERE category_id IS NOT NULL
) used
LEFT JOIN workspace_categories wc ON wc.workspace_id = used.workspace_id AND wc.category_id = used.category_id
WHERE wc.id IS NULL;

--changeset mati:067-add-movement-categories-workspace-category
ALTER TABLE movement_categories ADD COLUMN workspace_category_id BIGINT NULL;

--changeset mati:067-fill-movement-categories-workspace-category
UPDATE movement_categories mc
    INNER JOIN movements m ON m.id = mc.movement_id
    INNER JOIN workspace_categories wc ON wc.workspace_id = m.workspace_id AND wc.category_id = mc.category_id
SET mc.workspace_category_id = wc.id;

--changeset mati:067-drop-movement-categories-category-fk
ALTER TABLE movement_categories DROP FOREIGN KEY fk_movement_categories_category;

--changeset mati:067-swap-movement-categories-column
ALTER TABLE movement_categories
    DROP INDEX uq_movement_categories,
    DROP INDEX idx_movement_categories_category,
    DROP COLUMN category_id,
    MODIFY workspace_category_id BIGINT NOT NULL,
    ADD CONSTRAINT uq_movement_categories UNIQUE (movement_id, workspace_category_id),
    ADD CONSTRAINT fk_movement_categories_workspace_category
        FOREIGN KEY (workspace_category_id) REFERENCES workspace_categories (id);

--changeset mati:067-add-budget-workspace-category
ALTER TABLE budget ADD COLUMN workspace_category_id BIGINT NULL;

--changeset mati:067-fill-budget-workspace-category
UPDATE budget b
    INNER JOIN workspace_categories wc ON wc.workspace_id = b.workspace_id AND wc.category_id = b.category_id
SET b.workspace_category_id = wc.id;

--changeset mati:067-drop-budget-category-fk
ALTER TABLE budget DROP FOREIGN KEY fk_budget_category;

--changeset mati:067-swap-budget-column
ALTER TABLE budget
    DROP INDEX uq_budget_account_category_currency,
    DROP COLUMN category_id,
    ADD CONSTRAINT uq_budget_account_category_currency UNIQUE (workspace_id, workspace_category_id, currency_id),
    ADD CONSTRAINT fk_budget_workspace_category
        FOREIGN KEY (workspace_category_id) REFERENCES workspace_categories (id);

--changeset mati:067-add-category-rule-workspace-category
ALTER TABLE category_rule ADD COLUMN workspace_category_id BIGINT NULL;

--changeset mati:067-fill-category-rule-workspace-category
UPDATE category_rule r
    INNER JOIN workspace_categories wc ON wc.workspace_id = r.workspace_id AND wc.category_id = r.category_id
SET r.workspace_category_id = wc.id;

--changeset mati:067-drop-category-rule-category-fk
ALTER TABLE category_rule DROP FOREIGN KEY fk_category_rule_category;

--changeset mati:067-swap-category-rule-column
ALTER TABLE category_rule
    DROP COLUMN category_id,
    MODIFY workspace_category_id BIGINT NOT NULL,
    ADD CONSTRAINT fk_category_rule_workspace_category
        FOREIGN KEY (workspace_category_id) REFERENCES workspace_categories (id) ON DELETE CASCADE;

--changeset mati:067-add-badges-workspace-category
ALTER TABLE badges ADD COLUMN workspace_category_id BIGINT NULL;

--changeset mati:067-fill-badges-workspace-category
UPDATE badges b
    INNER JOIN workspace_categories wc ON wc.workspace_id = b.workspace_id AND wc.category_id = b.category_id
SET b.workspace_category_id = wc.id;

--changeset mati:067-drop-badges-category-fk
ALTER TABLE badges DROP FOREIGN KEY fk_badges_category;

--changeset mati:067-swap-badges-column
ALTER TABLE badges
    DROP INDEX uq_badges_workspace_category_period,
    DROP COLUMN category_id,
    ADD CONSTRAINT uq_badges_workspace_category_period
        UNIQUE (workspace_id, workspace_category_id, year, month, type),
    ADD CONSTRAINT fk_badges_workspace_category
        FOREIGN KEY (workspace_category_id) REFERENCES workspace_categories (id);
