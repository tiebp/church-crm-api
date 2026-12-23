-- Church-scoped family role configuration
CREATE TABLE membership.family_roles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    church_id UUID NOT NULL,
    code VARCHAR(50) NOT NULL,
    label VARCHAR(100) NOT NULL,
    sort_order INTEGER NOT NULL DEFAULT 0,
    active BOOLEAN NOT NULL DEFAULT true,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255)
);

-- Listing index scoped by church
CREATE INDEX idx_family_roles_church_sort_order
    ON membership.family_roles(church_id, sort_order);

-- Business rule: codes are unique per church, case-insensitively
CREATE UNIQUE INDEX idx_family_roles_unique_code_per_church
    ON membership.family_roles(church_id, lower(code));

-- Composite target for same-schema foreign keys
CREATE UNIQUE INDEX idx_family_roles_church_id_code
    ON membership.family_roles(church_id, code);

-- Backfill default roles for churches that already have people
INSERT INTO membership.family_roles
    (id, church_id, code, label, sort_order, active,
     created_at, updated_at, created_by, updated_by)
SELECT
    gen_random_uuid(),
    churches.church_id,
    defaults.code,
    defaults.label,
    defaults.sort_order,
    true,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP,
    'system',
    'system'
FROM (SELECT DISTINCT church_id FROM membership.people) churches
CROSS JOIN (VALUES
    ('husband', 'Husband', 0),
    ('wife', 'Wife', 1),
    ('child', 'Child', 2),
    ('other', 'Other', 3)
) AS defaults(code, label, sort_order)
ON CONFLICT DO NOTHING;

-- People keep their role codes, now constrained against configured roles
ALTER TABLE membership.people
    ALTER COLUMN family_role TYPE VARCHAR(50);

ALTER TABLE membership.people
    DROP CONSTRAINT chk_people_family_role;

ALTER TABLE membership.people
    ADD CONSTRAINT fk_people_family_role
        FOREIGN KEY (church_id, family_role)
        REFERENCES membership.family_roles(church_id, code);
