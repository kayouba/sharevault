CREATE TABLE app_user (
    id            UUID         PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    display_name  VARCHAR(120) NOT NULL,
    role          VARCHAR(20)  NOT NULL CHECK (role IN ('USER', 'ADMIN')),
    created_at    TIMESTAMPTZ  NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE document (
    id                UUID         PRIMARY KEY,
    owner_id          UUID         NOT NULL REFERENCES app_user (id),
    original_filename VARCHAR(255) NOT NULL,
    content_type      VARCHAR(120) NOT NULL,
    size_bytes        BIGINT       NOT NULL CHECK (size_bytes > 0),
    storage_key       VARCHAR(255) NOT NULL UNIQUE,
    checksum_sha256   VARCHAR(64)  NOT NULL,
    created_at        TIMESTAMPTZ  NOT NULL,
    deleted_at        TIMESTAMPTZ
);

CREATE INDEX idx_document_owner_active ON document (owner_id, created_at DESC) WHERE deleted_at IS NULL;

CREATE TABLE share_link (
    id            UUID         PRIMARY KEY,
    document_id   UUID         NOT NULL REFERENCES document (id),
    created_by    UUID         NOT NULL REFERENCES app_user (id),
    token         VARCHAR(64)  NOT NULL UNIQUE,
    expires_at    TIMESTAMPTZ,
    max_views     INTEGER      CHECK (max_views IS NULL OR max_views > 0),
    view_count    INTEGER      NOT NULL DEFAULT 0 CHECK (view_count >= 0),
    password_hash VARCHAR(255),
    revoked_at    TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT chk_share_link_quota CHECK (max_views IS NULL OR view_count <= max_views)
);

CREATE INDEX idx_share_link_document ON share_link (document_id);

CREATE TABLE access_log (
    id            BIGSERIAL    PRIMARY KEY,
    share_link_id UUID         REFERENCES share_link (id),
    occurred_at   TIMESTAMPTZ  NOT NULL,
    outcome       VARCHAR(32)  NOT NULL CHECK (outcome IN
                      ('GRANTED', 'EXPIRED', 'QUOTA_EXCEEDED', 'REVOKED', 'BAD_PASSWORD', 'NOT_FOUND')),
    ip_hash       VARCHAR(64)  NOT NULL,
    user_agent    VARCHAR(255),
    previous_hash VARCHAR(64)  NOT NULL,
    entry_hash    VARCHAR(64)  NOT NULL,
    CONSTRAINT chk_access_log_link_presence CHECK ((outcome = 'NOT_FOUND') = (share_link_id IS NULL))
);

CREATE INDEX idx_access_log_link ON access_log (share_link_id, id);

CREATE FUNCTION access_log_reject_modification() RETURNS TRIGGER
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'access_log est en insertion seule (% refusé)', TG_OP
        USING ERRCODE = 'insufficient_privilege';
END;
$$;

CREATE TRIGGER trg_access_log_no_update_delete
    BEFORE UPDATE OR DELETE ON access_log
    FOR EACH ROW EXECUTE FUNCTION access_log_reject_modification();

CREATE TRIGGER trg_access_log_no_truncate
    BEFORE TRUNCATE ON access_log
    FOR EACH STATEMENT EXECUTE FUNCTION access_log_reject_modification();
