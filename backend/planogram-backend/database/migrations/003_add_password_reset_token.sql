USE retailvision_dev;

CREATE TABLE IF NOT EXISTS password_reset_token (
    ResetTokenID  VARCHAR(64) NOT NULL,
    UserID        VARCHAR(64) NOT NULL,
    TokenHash     CHAR(64) NOT NULL,
    ExpiresAt     DATETIME NOT NULL,
    UsedAt        DATETIME NULL,
    RequestedAt   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (ResetTokenID),
    UNIQUE KEY uq_password_reset_token_hash (TokenHash),
    INDEX idx_password_reset_token_user (UserID),
    INDEX idx_password_reset_token_expiry (ExpiresAt),
    CONSTRAINT fk_password_reset_token_user
        FOREIGN KEY (UserID) REFERENCES `user` (UserID)
        ON UPDATE CASCADE ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
