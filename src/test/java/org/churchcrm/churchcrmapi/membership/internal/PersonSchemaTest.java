package org.churchcrm.churchcrmapi.membership.internal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class PersonSchemaTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void migrationCreatesPeopleTableWithExpectedColumnsAndIndexes() {
        List<String> columns = jdbcTemplate.queryForList("""
                SELECT column_name
                FROM information_schema.columns
                WHERE table_schema = 'membership'
                  AND table_name = 'people'
                """, String.class);

        assertThat(columns).contains(
                "id", "church_id", "family_id", "last_name", "first_name", "middle_name",
                "family_role", "date_of_birth", "cell_phone", "home_phone", "work_phone",
                "email", "social_networks", "status_code", "baptism_date", "membership_date",
                "friend_date", "created_at", "updated_at", "created_by", "updated_by");

        Integer indexCount = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM pg_indexes
                WHERE schemaname = 'membership'
                  AND indexname IN (
                      'idx_people_church_id',
                      'idx_people_family_id',
                      'idx_people_status_code',
                      'idx_families_church_id_id',
                      'idx_membership_statuses_church_id_code')
                """, Integer.class);

        assertThat(indexCount).isEqualTo(5);
    }

    @Test
    void familyRoleColumnIsWidenedAndUsesCompositeForeignKey() {
        List<String> familyRoleColumn = jdbcTemplate.queryForList("""
                SELECT data_type || ':' || character_maximum_length || ':' || is_nullable
                FROM information_schema.columns
                WHERE table_schema = 'membership'
                  AND table_name = 'people'
                  AND column_name = 'family_role'
                """, String.class);
        assertThat(familyRoleColumn).containsExactly("character varying:50:NO");

        Integer checkConstraintCount = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM information_schema.table_constraints
                WHERE table_schema = 'membership'
                  AND table_name = 'people'
                  AND constraint_name = 'chk_people_family_role'
                """, Integer.class);
        assertThat(checkConstraintCount).isZero();

        List<String> localColumns = jdbcTemplate.queryForList("""
                SELECT a.attname
                FROM pg_constraint c
                JOIN pg_class t ON t.oid = c.conrelid
                JOIN pg_namespace n ON n.oid = t.relnamespace
                JOIN LATERAL unnest(c.conkey) WITH ORDINALITY AS cols(attnum, ord) ON true
                JOIN pg_attribute a ON a.attrelid = t.oid AND a.attnum = cols.attnum
                WHERE n.nspname = 'membership'
                  AND t.relname = 'people'
                  AND c.conname = 'fk_people_family_role'
                ORDER BY cols.ord
                """, String.class);
        assertThat(localColumns).containsExactly("church_id", "family_role");

        String referencedTable = jdbcTemplate.queryForObject("""
                SELECT rn.nspname || '.' || rt.relname
                FROM pg_constraint c
                JOIN pg_class t ON t.oid = c.conrelid
                JOIN pg_namespace n ON n.oid = t.relnamespace
                JOIN pg_class rt ON rt.oid = c.confrelid
                JOIN pg_namespace rn ON rn.oid = rt.relnamespace
                WHERE n.nspname = 'membership'
                  AND t.relname = 'people'
                  AND c.conname = 'fk_people_family_role'
                """, String.class);
        assertThat(referencedTable).isEqualTo("membership.family_roles");

        List<String> referencedColumns = jdbcTemplate.queryForList("""
                SELECT a.attname
                FROM pg_constraint c
                JOIN pg_class t ON t.oid = c.conrelid
                JOIN pg_namespace n ON n.oid = t.relnamespace
                JOIN LATERAL unnest(c.confkey) WITH ORDINALITY AS cols(attnum, ord) ON true
                JOIN pg_attribute a ON a.attrelid = c.confrelid AND a.attnum = cols.attnum
                WHERE n.nspname = 'membership'
                  AND t.relname = 'people'
                  AND c.conname = 'fk_people_family_role'
                ORDER BY cols.ord
                """, String.class);
        assertThat(referencedColumns).containsExactly("church_id", "code");
    }

    @Test
    void familyRoleForeignKeyRejectsUnconfiguredRole() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = insertFamily(churchId);
        insertStatus(churchId, "member");

        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO membership.people
                    (id, church_id, family_id, last_name, family_role, status_code,
                     created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, 'Doe', 'guardian', 'member',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                """, UUID.randomUUID(), churchId, familyId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void familyRoleForeignKeyAllowsConfiguredRole() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = insertFamily(churchId);
        insertStatus(churchId, "member");
        insertFamilyRole(churchId, "guardian");

        assertThatCode(() -> jdbcTemplate.update("""
                INSERT INTO membership.people
                    (id, church_id, family_id, last_name, family_role, status_code,
                     created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, 'Doe', 'guardian', 'member',
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                """, UUID.randomUUID(), churchId, familyId))
                .doesNotThrowAnyException();
    }

    @Test
    void socialNetworksColumnIsNullableJsonb() {
        List<String> columns = jdbcTemplate.queryForList("""
                SELECT column_name || ':' || data_type || ':' || is_nullable
                FROM information_schema.columns
                WHERE table_schema = 'membership'
                  AND table_name = 'people'
                  AND column_name = 'social_networks'
                """, String.class);

        assertThat(columns).containsExactly("social_networks:jsonb:YES");
    }

    @Test
    void socialNetworksAreStoredAsJsonb() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = insertFamily(churchId);
        UUID personId = insertPerson(churchId, familyId, "guest");

        jdbcTemplate.update("""
                UPDATE membership.people
                SET social_networks = ?::jsonb
                WHERE id = ?
                """, "{\"facebook\":\"jane.doe\",\"instagram\":\"janedoe\"}", personId);

        String facebook = jdbcTemplate.queryForObject("""
                SELECT jsonb_extract_path_text(social_networks, 'facebook')
                FROM membership.people
                WHERE id = ?
                """, String.class, personId);
        String instagram = jdbcTemplate.queryForObject("""
                SELECT jsonb_extract_path_text(social_networks, 'instagram')
                FROM membership.people
                WHERE id = ?
                """, String.class, personId);

        assertThat(facebook).isEqualTo("jane.doe");
        assertThat(instagram).isEqualTo("janedoe");
    }

    @Test
    void invalidJsonIsRejectedBySocialNetworksColumn() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = insertFamily(churchId);
        UUID personId = insertPerson(churchId, familyId, "guest");

        assertThatThrownBy(() -> jdbcTemplate.update("""
                UPDATE membership.people
                SET social_networks = ?::jsonb
                WHERE id = ?
                """, "not-json", personId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void noSocialNetworksTableExists() {
        Integer tableCount = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM information_schema.tables
                WHERE table_schema = 'membership'
                  AND table_name = 'person_social_networks'
                """, Integer.class);

        assertThat(tableCount).isZero();
    }

    @Test
    void foreignKeysStayInsideMembershipSchemaAndChurchIdHasNoForeignKey() {
        List<String> referencedSchemas = jdbcTemplate.queryForList("""
                SELECT DISTINCT ccu.table_schema
                FROM information_schema.table_constraints tc
                JOIN information_schema.constraint_column_usage ccu
                  ON tc.constraint_name = ccu.constraint_name
                 AND tc.constraint_schema = ccu.constraint_schema
                WHERE tc.constraint_type = 'FOREIGN KEY'
                  AND tc.table_schema = 'membership'
                  AND tc.table_name = 'people'
                """, String.class);

        assertThat(referencedSchemas).containsOnly("membership");

        Integer churchIdForeignKeyCount = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM (
                    SELECT tc.constraint_name
                    FROM information_schema.table_constraints tc
                    JOIN information_schema.key_column_usage kcu
                      ON tc.constraint_name = kcu.constraint_name
                     AND tc.constraint_schema = kcu.constraint_schema
                    WHERE tc.constraint_type = 'FOREIGN KEY'
                      AND tc.table_schema = 'membership'
                      AND tc.table_name = 'people'
                    GROUP BY tc.constraint_name
                    HAVING count(*) = 1 AND min(kcu.column_name) = 'church_id'
                ) single_column_church_foreign_keys
                """, Integer.class);

        assertThat(churchIdForeignKeyCount).isZero();
    }

    private UUID insertFamily(UUID churchId) {
        UUID familyId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO membership.families
                    (id, church_id, congregation_id, name, created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                """, familyId, churchId, UUID.randomUUID(), "Family " + familyId);
        return familyId;
    }

    private void insertStatus(UUID churchId, String statusCode) {
        jdbcTemplate.update("""
                INSERT INTO membership.membership_statuses
                    (id, church_id, code, label, sort_order, is_default, active,
                     created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, ?, 0, false, true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                ON CONFLICT DO NOTHING
                """, UUID.randomUUID(), churchId, statusCode, statusCode);
    }

    private void insertFamilyRole(UUID churchId, String code) {
        jdbcTemplate.update("""
                INSERT INTO membership.family_roles
                    (id, church_id, code, label, sort_order, active,
                     created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, ?, 0, true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                ON CONFLICT DO NOTHING
                """, UUID.randomUUID(), churchId, code, code);
    }

    private UUID insertPerson(UUID churchId, UUID familyId, String statusCode) {
        insertStatus(churchId, statusCode);
        insertFamilyRole(churchId, "other");

        UUID personId = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO membership.people
                    (id, church_id, family_id, last_name, family_role, status_code,
                     created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, 'Doe', 'other', ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                """, personId, churchId, familyId, statusCode);
        return personId;
    }
}
