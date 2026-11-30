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
                    (id, church_id, name, created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                """, familyId, churchId, "Family " + familyId);
        return familyId;
    }

    private UUID insertPerson(UUID churchId, UUID familyId, String statusCode) {
        jdbcTemplate.update("""
                INSERT INTO membership.membership_statuses
                    (id, church_id, code, label, sort_order, is_default, active,
                     created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, ?, 0, false, true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                ON CONFLICT DO NOTHING
                """, UUID.randomUUID(), churchId, statusCode, statusCode);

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
