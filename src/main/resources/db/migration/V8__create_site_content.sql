CREATE TABLE site_revision (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    status        VARCHAR(12)  NOT NULL CHECK (status IN ('draft', 'published', 'archived')),
    content       JSONB        NOT NULL DEFAULT '{}',
    note          VARCHAR(200),
    created_by    UUID REFERENCES user_account(id) ON DELETE SET NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at  TIMESTAMPTZ
);

CREATE UNIQUE INDEX uq_site_revision_single_draft ON site_revision (status) WHERE status = 'draft';
CREATE UNIQUE INDEX uq_site_revision_single_published ON site_revision (status) WHERE status = 'published';
CREATE INDEX idx_site_revision_published_at ON site_revision (published_at DESC);

CREATE TABLE site_asset (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    content_type  VARCHAR(50)  NOT NULL,
    size_bytes    INTEGER      NOT NULL CHECK (size_bytes > 0),
    data          BYTEA        NOT NULL,
    created_by    UUID REFERENCES user_account(id) ON DELETE SET NULL,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
