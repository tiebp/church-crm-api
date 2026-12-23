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
class FamilyRoleSchemaTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void migrationCreatesFamilyRolesTableWithColumnsAndIndexes() {
        List<String> columns = jdbcTemplate.queryForList("""
                SELECT column_name
                FROM information_schema.columns
                WHERE table_schema = 'membership'
                  AND table_name = 'family_roles'
                ORDER BY ordinal_position
                """, String.class);

        assertThat(columns).containsExactly(
                "id", "church_id", "code", "label", "sort_order", "active",
                "created_at", "updated_at", "created_by", "updated_by");

        List<String> indexes = jdbcTemplate.queryForList("""
                SELECT indexname
                FROM pg_indexes
                WHERE schemaname = 'membership'
                  AND tablename = 'family_roles'
                """, String.class);

        assertThat(indexes).contains(
                "idx_family_roles_church_sort_order",
                "idx_family_roles_unique_code_per_church",
                "idx_family_roles_church_id_code");

        List<String> codeColumn = jdbcTemplate.queryForList("""
                SELECT data_type || ':' || character_maximum_length || ':' || is_nullable
                FROM information_schema.columns
                WHERE table_schema = 'membership'
                  AND table_name = 'family_roles'
                  AND column_name = 'code'
                """, String.class);

        assertThat(codeColumn).containsExactly("character varying:50:NO");
    }

    @Test
    void uniqueIndexRejectsCaseInsensitiveDuplicateCodeWithinChurch() {
        UUID churchId = UUID.randomUUID();
        insertRole(churchId, "husband", "Husband", 0);

        assertThatThrownBy(() -> insertRole(churchId, "Husband", "Husband 2", 1))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameCodeIsAllowedInAnotherChurch() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        insertRole(churchX, "husband", "Husband", 0);

        assertThatCode(() -> insertRole(churchY, "husband", "Husband", 0))
                .doesNotThrowAnyException();
    }

    @Test
    void churchIdHasNoCrossSchemaForeignKey() {
        Integer foreignKeyCount = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM information_schema.table_constraints tc
                JOIN information_schema.key_column_usage kcu
                  ON tc.constraint_name = kcu.constraint_name
                 AND tc.constraint_schema = kcu.constraint_schema
                WHERE tc.constraint_type = 'FOREIGN KEY'
                  AND tc.table_schema = 'membership'
                  AND tc.table_name = 'family_roles'
                  AND kcu.column_name = 'church_id'
                """, Integer.class);

        assertThat(foreignKeyCount).isZero();
    }

    private void insertRole(UUID churchId, String code, String label, int sortOrder) {
        jdbcTemplate.update("""
                INSERT INTO membership.family_roles
                    (id, church_id, code, label, sort_order, active,
                     created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, ?, ?, true,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                """, UUID.randomUUID(), churchId, code, label, sortOrder);
    }
}
