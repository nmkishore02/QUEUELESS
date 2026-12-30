-- QUEUELESS schema, version 1.
-- Flyway runs this once and records it in flyway_schema_history.
-- Never edit a migration that has already run: add a new V<n>__ file instead.

CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    full_name     VARCHAR(100) NOT NULL,
    email         VARCHAR(150) NOT NULL,
    phone         VARCHAR(20)  NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          ENUM('CUSTOMER','ADMIN') NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE TABLE services (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    name                VARCHAR(100) NOT NULL,
    code                VARCHAR(5)   NOT NULL,
    description         VARCHAR(255) NULL,
    avg_service_minutes INT          NOT NULL,
    active              BIT(1)       NOT NULL DEFAULT b'1',
    created_at          DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_services_name UNIQUE (name),
    CONSTRAINT uk_services_code UNIQUE (code),
    CONSTRAINT ck_services_avg_minutes CHECK (avg_service_minutes > 0)
) ENGINE=InnoDB;

CREATE TABLE tokens (
    id           BIGINT      NOT NULL AUTO_INCREMENT,
    user_id      BIGINT      NOT NULL,
    service_id   BIGINT      NOT NULL,
    queue_date   DATE        NOT NULL,
    sequence_no  INT         NOT NULL,
    token_number VARCHAR(12) NOT NULL,
    status       ENUM('WAITING','CALLED','COMPLETED','CANCELLED','NO_SHOW') NOT NULL,
    created_at   DATETIME(6) NOT NULL,
    called_at    DATETIME(6) NULL,
    completed_at DATETIME(6) NULL,
    cancelled_at DATETIME(6) NULL,

    -- 1 while the token is active, NULL once it is finished.
    -- MySQL allows many NULLs in a unique index, so the unique key below
    -- permits unlimited finished tokens but only ONE active token per
    -- customer per service. This is the database-level duplicate guard.
    active_flag  TINYINT GENERATED ALWAYS AS
                 (CASE WHEN status IN ('WAITING','CALLED') THEN 1 ELSE NULL END) VIRTUAL,

    PRIMARY KEY (id),
    CONSTRAINT fk_tokens_user    FOREIGN KEY (user_id)    REFERENCES users (id),
    CONSTRAINT fk_tokens_service FOREIGN KEY (service_id) REFERENCES services (id),
    -- A number is issued once per service per day.
    CONSTRAINT uk_tokens_service_date_seq UNIQUE (service_id, queue_date, sequence_no),
    CONSTRAINT uk_tokens_one_active       UNIQUE (user_id, service_id, active_flag),
    -- Supports "who is waiting in this queue today, in order".
    INDEX idx_tokens_queue (service_id, queue_date, status, sequence_no)
) ENGINE=InnoDB;

CREATE TABLE token_status_history (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    token_id    BIGINT       NOT NULL,
    from_status ENUM('WAITING','CALLED','COMPLETED','CANCELLED','NO_SHOW') NULL,
    to_status   ENUM('WAITING','CALLED','COMPLETED','CANCELLED','NO_SHOW') NOT NULL,
    changed_by  BIGINT       NOT NULL,
    changed_at  DATETIME(6)  NOT NULL,
    note        VARCHAR(255) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_history_token FOREIGN KEY (token_id)   REFERENCES tokens (id),
    CONSTRAINT fk_history_user  FOREIGN KEY (changed_by) REFERENCES users (id),
    INDEX idx_history_token (token_id, changed_at)
) ENGINE=InnoDB;

-- One row per service per day holding the last number issued.
-- Read with SELECT ... FOR UPDATE when generating a token.
CREATE TABLE token_sequences (
    service_id    BIGINT NOT NULL,
    queue_date    DATE   NOT NULL,
    last_sequence INT    NOT NULL,
    PRIMARY KEY (service_id, queue_date),
    CONSTRAINT fk_sequences_service FOREIGN KEY (service_id) REFERENCES services (id)
) ENGINE=InnoDB;
