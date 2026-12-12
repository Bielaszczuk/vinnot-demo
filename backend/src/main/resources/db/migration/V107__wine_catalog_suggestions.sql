-- #563 S4: catalog values the AI proposes for a wine's missing grapes, region or country. A suggestion never changes
-- the catalog by itself: an admin or moderator approves it (the value is then applied to the wine) or rejects it.
-- At most one pending suggestion exists per wine and field; decided rows are kept as the review trail.
CREATE TABLE wine_catalog_suggestions (
    id             uuid PRIMARY KEY,
    wine_id        uuid         NOT NULL REFERENCES wines (id) ON DELETE CASCADE,
    field          varchar(20)  NOT NULL CONSTRAINT chk_wine_catalog_suggestions_field
        CHECK (field IN ('GRAPES', 'REGION', 'COUNTRY')),
    proposed_value varchar(300) NOT NULL,
    confidence     varchar(10) CONSTRAINT chk_wine_catalog_suggestions_confidence
        CHECK (confidence IN ('HIGH', 'MEDIUM')),
    status         varchar(20)  NOT NULL DEFAULT 'PENDING' CONSTRAINT chk_wine_catalog_suggestions_status
        CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    created_at     timestamptz  NOT NULL DEFAULT now(),
    reviewed_by    uuid REFERENCES users (id) ON DELETE SET NULL,
    reviewed_at    timestamptz
);

CREATE UNIQUE INDEX ux_wine_catalog_suggestions_pending
    ON wine_catalog_suggestions (wine_id, field) WHERE status = 'PENDING';

CREATE INDEX idx_wine_catalog_suggestions_pending_created
    ON wine_catalog_suggestions (created_at, id) WHERE status = 'PENDING';

CREATE INDEX idx_wine_catalog_suggestions_reviewed_by
    ON wine_catalog_suggestions (reviewed_by);
