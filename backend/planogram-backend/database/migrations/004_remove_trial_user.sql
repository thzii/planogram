-- Run against the selected canonical database before deploying the four-role code.
-- Preserve legacy identities without granting them operational access.
-- DML commits before the enum DDL (MariaDB ALTER TABLE commits implicitly).
START TRANSACTION;

UPDATE user_session AS sessions
JOIN `user` AS accounts ON accounts.UserID = sessions.UserID
SET sessions.RevokedAt = CURRENT_TIMESTAMP
WHERE accounts.Role = 'TRIAL_USER' AND sessions.RevokedAt IS NULL;

UPDATE `user`
SET IsActive = FALSE, Role = 'FIELD_AGENT', UpdatedAt = CURRENT_TIMESTAMP
WHERE Role = 'TRIAL_USER';

COMMIT;

ALTER TABLE `user`
MODIFY COLUMN Role ENUM('SYSTEM_ADMIN', 'ADMIN', 'SALES_MANAGER', 'FIELD_AGENT') NOT NULL;
