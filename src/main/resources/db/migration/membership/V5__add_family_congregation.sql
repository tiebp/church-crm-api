-- Link families to a congregation in the same church.
-- Existing families are assigned to their church's main congregation.

ALTER TABLE membership.families
    ADD COLUMN congregation_id UUID;

UPDATE membership.families f
SET congregation_id = c.id
FROM organization.congregations c
WHERE c.church_id = f.church_id
  AND c.is_main = true;

ALTER TABLE membership.families
    ALTER COLUMN congregation_id SET NOT NULL;

CREATE INDEX idx_families_congregation_id
    ON membership.families(congregation_id);
