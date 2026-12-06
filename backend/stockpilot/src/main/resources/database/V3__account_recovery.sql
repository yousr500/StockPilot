ALTER TABLE users
    ADD COLUMN approved BOOLEAN NOT NULL DEFAULT TRUE AFTER active;

DELETE rp FROM role_permissions rp
JOIN roles r ON r.id=rp.role_id
JOIN permissions p ON p.id=rp.permission_id
WHERE r.name='MANAGER' AND p.code='USER_VIEW';

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NULL,
    email_hash CHAR(64) NOT NULL,
    token_hash CHAR(64) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at DATETIME NULL,
    used_at DATETIME NULL,
    PRIMARY KEY (id),
    KEY ix_password_reset_email_created (email_hash, created_at),
    KEY ix_password_reset_user (user_id),
    UNIQUE KEY uq_password_reset_token_hash (token_hash),
    CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS password_reset_rate_limits (
    email_hash CHAR(64) NOT NULL,
    window_started_at DATETIME NOT NULL,
    request_count INT NOT NULL DEFAULT 0,
    PRIMARY KEY (email_hash)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
