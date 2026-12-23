# Spec Delta

## MODIFIED Requirements

### Requirement: Family roster
The family read model SHALL embed the family's people in a `people` array ordered by each person's church-configured family role `sortOrder`, then last name, first name, and id. Each entry SHALL include the family role code, the resolved family role label, the resolved `familyName`, and the current membership status label, including inactive statuses and inactive roles.

#### Scenario: Empty roster
- **GIVEN** a family with no people
- **WHEN** the family is read
- **THEN** the response contains `people: []`

#### Scenario: Roster order
- **GIVEN** a family with people in several roles configured with ascending sort orders
- **WHEN** the family is read
- **THEN** `people` lists the members in ascending role `sortOrder`, with last name, first name, and id as tie-breakers

#### Scenario: Configured role order controls the roster
- **GIVEN** a church configures a custom family role with a lower `sortOrder` than an existing role and a family has people in both
- **WHEN** the family is read
- **THEN** the person in the lower-`sortOrder` role appears first, regardless of creation order

#### Scenario: Inactive status label is resolved
- **GIVEN** a family member whose membership status is inactive
- **WHEN** the family is read
- **THEN** that person's `membershipInfo.statusLabel` contains the current label for the status code

#### Scenario: Inactive role label is resolved
- **GIVEN** a family member whose family role is inactive
- **WHEN** the family is read
- **THEN** that person's `familyRoleLabel` contains the current configured label

#### Scenario: New person appears in roster
- **GIVEN** a family with an existing roster
- **WHEN** a person is created in that family
- **THEN** a subsequent family read includes the new person
