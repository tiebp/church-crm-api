-- Supporting unique indexes for same-schema composite foreign keys
CREATE UNIQUE INDEX idx_families_church_id_id
    ON membership.families(church_id, id);

CREATE UNIQUE INDEX idx_membership_statuses_church_id_code
    ON membership.membership_statuses(church_id, code);

-- Create people table
CREATE TABLE membership.people (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    church_id UUID NOT NULL,
    family_id UUID NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    first_name VARCHAR(50),
    middle_name VARCHAR(100),
    family_role VARCHAR(20) NOT NULL,
    date_of_birth DATE,
    cell_phone VARCHAR(20),
    home_phone VARCHAR(20),
    work_phone VARCHAR(20),
    email VARCHAR(254),
    social_networks JSONB,
    status_code VARCHAR(50) NOT NULL,
    baptism_date DATE,
    membership_date DATE,
    friend_date DATE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(255),
    updated_by VARCHAR(255),
    CONSTRAINT chk_people_family_role
        CHECK (family_role IN ('husband', 'wife', 'child', 'other'))
);

-- Lookup indexes scoped by church, family, and membership status
CREATE INDEX idx_people_church_id
    ON membership.people(church_id);

CREATE INDEX idx_people_family_id
    ON membership.people(family_id);

CREATE INDEX idx_people_status_code
    ON membership.people(status_code);

-- Same-schema composite foreign keys; no cross-schema foreign key is added
ALTER TABLE membership.people
    ADD CONSTRAINT fk_people_family
        FOREIGN KEY (church_id, family_id)
        REFERENCES membership.families(church_id, id);

ALTER TABLE membership.people
    ADD CONSTRAINT fk_people_status
        FOREIGN KEY (church_id, status_code)
        REFERENCES membership.membership_statuses(church_id, code);

