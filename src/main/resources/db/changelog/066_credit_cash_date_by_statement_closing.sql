--liquibase formatted sql

--changeset mati:066-movements-add-credit-cycle
ALTER TABLE movements
    ADD COLUMN credit_cycle VARCHAR(12) NOT NULL DEFAULT 'CLOSING';

--changeset mati:066-credit-cash-date-by-statement-closing
ALTER TABLE movements
    MODIFY COLUMN cash_date DATE
        GENERATED ALWAYS AS (
            CASE
                WHEN `type` = 'CREDITO' THEN
                    CASE
                        WHEN credit_cycle = 'ONE_MONTH' THEN DATE_ADD(`date`, INTERVAL 1 MONTH)
                        WHEN `date` <= DATE_SUB(
                                LAST_DAY(`date`),
                                INTERVAL CASE WEEKDAY(LAST_DAY(`date`)) WHEN 0 THEN 3 WHEN 5 THEN 2 WHEN 6 THEN 3 ELSE 1 END DAY)
                            THEN DATE_ADD(LAST_DAY(`date`), INTERVAL 1 DAY)
                        ELSE DATE_ADD(LAST_DAY(DATE_ADD(`date`, INTERVAL 1 MONTH)), INTERVAL 1 DAY)
                    END
                ELSE `date`
            END
        ) STORED;
