-- The nine application tables with their keys, constraints and indexes.
-- All foreign keys are ON DELETE RESTRICT: referenced rows cannot be deleted.

CREATE TABLE app_user (
    id                    BIGINT       GENERATED ALWAYS AS IDENTITY,
    email                 VARCHAR(100) NOT NULL,
    full_name             VARCHAR(100) NOT NULL,
    password_hash         VARCHAR(100) NOT NULL,
    role                  VARCHAR(20)  NOT NULL,
    active                BOOLEAN      NOT NULL DEFAULT true,
    failed_login_attempts INTEGER      NOT NULL DEFAULT 0,
    locked_until          TIMESTAMPTZ,
    created_at            TIMESTAMPTZ  NOT NULL,
    updated_at            TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_app_user PRIMARY KEY (id),
    CONSTRAINT uq_app_user_email UNIQUE (email),
    CONSTRAINT ck_app_user_email_lowercase CHECK (email = lower(email)),
    CONSTRAINT ck_app_user_role CHECK (role IN ('ADMIN', 'ANALYST', 'ENGINEER')),
    CONSTRAINT ck_app_user_failed_login_attempts CHECK (failed_login_attempts >= 0)
);

CREATE TABLE asset (
    id              BIGINT       GENERATED ALWAYS AS IDENTITY,
    name            VARCHAR(100) NOT NULL,
    asset_type      VARCHAR(20)  NOT NULL,
    ip_address      INET,
    hostname        VARCHAR(253),
    owner_id        BIGINT       NOT NULL,
    criticality     INTEGER      NOT NULL,
    internet_facing BOOLEAN      NOT NULL DEFAULT false,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_asset PRIMARY KEY (id),
    CONSTRAINT uq_asset_name UNIQUE (name),
    CONSTRAINT fk_asset_owner FOREIGN KEY (owner_id) REFERENCES app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_asset_type CHECK (
        asset_type IN ('SERVER', 'WORKSTATION', 'WEB_APP', 'CONTAINER', 'NETWORK_DEVICE', 'DATABASE')),
    CONSTRAINT ck_asset_criticality CHECK (criticality BETWEEN 1 AND 5),
    CONSTRAINT ck_asset_has_address CHECK (ip_address IS NOT NULL OR hostname IS NOT NULL)
);

CREATE TABLE cvss_vector (
    vector     VARCHAR(100) NOT NULL,
    base_score NUMERIC(3, 1) NOT NULL,
    CONSTRAINT pk_cvss_vector PRIMARY KEY (vector),
    CONSTRAINT ck_cvss_vector_version CHECK (vector LIKE 'CVSS:3.1/%'),
    CONSTRAINT ck_cvss_vector_base_score CHECK (base_score BETWEEN 0 AND 10)
);

CREATE TABLE severity_level (
    code      VARCHAR(10)   NOT NULL,
    min_score NUMERIC(3, 1) NOT NULL,
    max_score NUMERIC(3, 1) NOT NULL,
    sla_days  INTEGER       NOT NULL,
    CONSTRAINT pk_severity_level PRIMARY KEY (code),
    CONSTRAINT uq_severity_level_min_score UNIQUE (min_score),
    CONSTRAINT uq_severity_level_max_score UNIQUE (max_score),
    CONSTRAINT ck_severity_level_code CHECK (code IN ('NONE', 'LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT ck_severity_level_sla_days CHECK (sla_days > 0),
    CONSTRAINT ck_severity_level_range CHECK (0 <= min_score AND min_score <= max_score AND max_score <= 10),
    CONSTRAINT ex_severity_level_no_overlap EXCLUDE USING gist (numrange(min_score, max_score, '[]') WITH &&)
);

CREATE TABLE vulnerability (
    id          BIGINT       GENERATED ALWAYS AS IDENTITY,
    cve_id      VARCHAR(20)  NOT NULL,
    title       VARCHAR(200) NOT NULL,
    description TEXT,
    cvss_vector VARCHAR(100) NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_vulnerability PRIMARY KEY (id),
    CONSTRAINT uq_vulnerability_cve_id UNIQUE (cve_id),
    CONSTRAINT fk_vulnerability_cvss_vector
        FOREIGN KEY (cvss_vector) REFERENCES cvss_vector (vector) ON DELETE RESTRICT,
    CONSTRAINT ck_vulnerability_cve_id CHECK (cve_id ~ '^CVE-[0-9]{4}-[0-9]{4,}$')
);

CREATE TABLE finding (
    id               BIGINT        GENERATED ALWAYS AS IDENTITY,
    asset_id         BIGINT        NOT NULL,
    vulnerability_id BIGINT        NOT NULL,
    status           VARCHAR(10)   NOT NULL DEFAULT 'OPEN',
    risk_score       NUMERIC(5, 2) NOT NULL,
    risk_strategy    VARCHAR(30)   NOT NULL,
    created_at       TIMESTAMPTZ   NOT NULL,
    updated_at       TIMESTAMPTZ   NOT NULL,
    CONSTRAINT pk_finding PRIMARY KEY (id),
    CONSTRAINT uq_finding_asset_vulnerability UNIQUE (asset_id, vulnerability_id),
    CONSTRAINT fk_finding_asset FOREIGN KEY (asset_id) REFERENCES asset (id) ON DELETE RESTRICT,
    CONSTRAINT fk_finding_vulnerability
        FOREIGN KEY (vulnerability_id) REFERENCES vulnerability (id) ON DELETE RESTRICT,
    CONSTRAINT ck_finding_status CHECK (status IN ('OPEN', 'RESOLVED', 'ACCEPTED')),
    CONSTRAINT ck_finding_risk_score CHECK (risk_score BETWEEN 0 AND 100),
    CONSTRAINT ck_finding_risk_strategy CHECK (
        risk_strategy IN ('CVSS_ONLY', 'ASSET_WEIGHTED', 'EXPOSURE_AWARE'))
);

CREATE TABLE remediation_task (
    id          BIGINT      GENERATED ALWAYS AS IDENTITY,
    finding_id  BIGINT      NOT NULL,
    assignee_id BIGINT      NOT NULL,
    created_by  BIGINT      NOT NULL,
    status      VARCHAR(15) NOT NULL DEFAULT 'OPEN',
    due_date    DATE        NOT NULL,
    version     INTEGER     NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_remediation_task PRIMARY KEY (id),
    CONSTRAINT fk_remediation_task_finding
        FOREIGN KEY (finding_id) REFERENCES finding (id) ON DELETE RESTRICT,
    CONSTRAINT fk_remediation_task_assignee
        FOREIGN KEY (assignee_id) REFERENCES app_user (id) ON DELETE RESTRICT,
    CONSTRAINT fk_remediation_task_created_by
        FOREIGN KEY (created_by) REFERENCES app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_remediation_task_status CHECK (
        status IN ('OPEN', 'IN_PROGRESS', 'FIXED', 'VERIFIED', 'REOPENED', 'RISK_ACCEPTED'))
);

CREATE TABLE task_status_history (
    id         BIGINT      GENERATED ALWAYS AS IDENTITY,
    task_id    BIGINT      NOT NULL,
    changed_by BIGINT      NOT NULL,
    old_status VARCHAR(15),
    new_status VARCHAR(15) NOT NULL,
    reason     TEXT,
    undo_of_id BIGINT,
    changed_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_task_status_history PRIMARY KEY (id),
    CONSTRAINT uq_task_status_history_undo_of UNIQUE (undo_of_id),
    CONSTRAINT fk_task_status_history_task
        FOREIGN KEY (task_id) REFERENCES remediation_task (id) ON DELETE RESTRICT,
    CONSTRAINT fk_task_status_history_changed_by
        FOREIGN KEY (changed_by) REFERENCES app_user (id) ON DELETE RESTRICT,
    CONSTRAINT fk_task_status_history_undo_of
        FOREIGN KEY (undo_of_id) REFERENCES task_status_history (id) ON DELETE RESTRICT,
    CONSTRAINT ck_task_status_history_old_status CHECK (
        old_status IN ('OPEN', 'IN_PROGRESS', 'FIXED', 'VERIFIED', 'REOPENED', 'RISK_ACCEPTED')),
    CONSTRAINT ck_task_status_history_new_status CHECK (
        new_status IN ('OPEN', 'IN_PROGRESS', 'FIXED', 'VERIFIED', 'REOPENED', 'RISK_ACCEPTED')),
    CONSTRAINT ck_task_status_history_status_changed CHECK (old_status <> new_status),
    CONSTRAINT ck_task_status_history_accept_reason CHECK (new_status <> 'RISK_ACCEPTED' OR reason IS NOT NULL),
    CONSTRAINT ck_task_status_history_undo_not_self CHECK (undo_of_id <> id)
);

CREATE TABLE audit_log (
    id          BIGINT      GENERATED ALWAYS AS IDENTITY,
    actor_id    BIGINT,
    action      VARCHAR(50) NOT NULL,
    entity_type VARCHAR(30),
    entity_id   BIGINT,
    details     TEXT,
    occurred_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_audit_log PRIMARY KEY (id),
    CONSTRAINT fk_audit_log_actor FOREIGN KEY (actor_id) REFERENCES app_user (id) ON DELETE RESTRICT,
    CONSTRAINT ck_audit_log_entity CHECK ((entity_type IS NULL) = (entity_id IS NULL))
);

-- PostgreSQL indexes only primary keys and unique constraints by itself.

CREATE INDEX ix_asset_owner ON asset (owner_id);
CREATE INDEX ix_asset_type_criticality ON asset (asset_type, criticality);

CREATE INDEX ix_vulnerability_cvss_vector ON vulnerability (cvss_vector);

CREATE INDEX ix_finding_vulnerability ON finding (vulnerability_id);
CREATE INDEX ix_finding_status ON finding (status);

-- At most one unfinished task per finding.
CREATE UNIQUE INDEX uq_remediation_task_one_open_per_finding ON remediation_task (finding_id)
    WHERE status NOT IN ('VERIFIED', 'RISK_ACCEPTED');
CREATE INDEX ix_remediation_task_finding ON remediation_task (finding_id);
CREATE INDEX ix_remediation_task_assignee_status ON remediation_task (assignee_id, status);
CREATE INDEX ix_remediation_task_open_due_date ON remediation_task (due_date)
    WHERE status NOT IN ('VERIFIED', 'RISK_ACCEPTED');
CREATE INDEX ix_remediation_task_created_by ON remediation_task (created_by);

CREATE INDEX ix_task_status_history_task_changed_at ON task_status_history (task_id, changed_at);
CREATE INDEX ix_task_status_history_changed_by ON task_status_history (changed_by);

CREATE INDEX ix_audit_log_occurred_at ON audit_log (occurred_at);
CREATE INDEX ix_audit_log_actor ON audit_log (actor_id);
