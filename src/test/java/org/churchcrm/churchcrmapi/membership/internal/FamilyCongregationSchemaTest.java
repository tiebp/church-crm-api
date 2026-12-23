package org.churchcrm.churchcrmapi.membership.internal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class FamilyCongregationSchemaTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private DataSource dataSource;

    @Test
    void v5AddsRequiredCongregationColumnIndexAndNoForeignKey() {
        List<String> column = jdbcTemplate.queryForList("""
                SELECT data_type || ':' || is_nullable
                FROM information_schema.columns
                WHERE table_schema = 'membership'
                  AND table_name = 'families'
                  AND column_name = 'congregation_id'
                """, String.class);
        assertThat(column).containsExactly("uuid:NO");

        List<String> indexes = jdbcTemplate.queryForList("""
                SELECT indexname
                FROM pg_indexes
                WHERE schemaname = 'membership'
                  AND tablename = 'families'
                  AND indexname = 'idx_families_congregation_id'
                """, String.class);
        assertThat(indexes).containsExactly("idx_families_congregation_id");

        Integer foreignKeyCount = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM information_schema.table_constraints tc
                JOIN information_schema.key_column_usage kcu
                  ON tc.constraint_name = kcu.constraint_name
                 AND tc.constraint_schema = kcu.constraint_schema
                WHERE tc.constraint_type = 'FOREIGN KEY'
                  AND tc.table_schema = 'membership'
                  AND tc.table_name = 'families'
                  AND kcu.column_name = 'congregation_id'
                """, Integer.class);
        assertThat(foreignKeyCount).isZero();
    }

    @Test
    void nullableLegacyInsertIsRejectedAfterV5() {
        UUID churchId = UUID.randomUUID();
        assertThatThrownBy(() -> jdbcTemplate.update("""
                INSERT INTO membership.families
                    (id, church_id, name, created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, 'Family', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                """, UUID.randomUUID(), churchId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void v5BackfillsExistingFamiliesFromEachChurchsMainCongregation() {
        jdbcTemplate.execute("DROP INDEX IF EXISTS membership.idx_families_congregation_id");
        jdbcTemplate.execute("ALTER TABLE membership.families DROP COLUMN IF EXISTS congregation_id");

        UUID churchA = insertChurch();
        UUID mainA = insertCongregation(churchA, "Main A", true);
        insertCongregation(churchA, "North A", false);
        UUID churchB = insertChurch();
        UUID mainB = insertCongregation(churchB, "Main B", true);

        UUID familyA = insertLegacyFamily(churchA, "Family A");
        UUID familyB = insertLegacyFamily(churchB, "Family B");

        new ResourceDatabasePopulator(
                new ClassPathResource("db/migration/membership/V5__add_family_congregation.sql"))
                .execute(dataSource);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT congregation_id FROM membership.families WHERE id = ?",
                UUID.class, familyA)).isEqualTo(mainA);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT congregation_id FROM membership.families WHERE id = ?",
                UUID.class, familyB)).isEqualTo(mainB);

        List<String> column = jdbcTemplate.queryForList("""
                SELECT data_type || ':' || is_nullable
                FROM information_schema.columns
                WHERE table_schema = 'membership'
                  AND table_name = 'families'
                  AND column_name = 'congregation_id'
                """, String.class);
        assertThat(column).containsExactly("uuid:NO");
    }

    private UUID insertChurch() {
        UUID churchId = UUID.randomUUID();
        jdbcTemplate.update(
                "INSERT INTO organization.churches (id, name, host_name) VALUES (?, ?, ?)",
                churchId, "Test Church", "church-" + churchId);
        return churchId;
    }

    private UUID insertCongregation(UUID churchId, String name, boolean isMain) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO organization.congregations (id, church_id, name, is_main)
                VALUES (?, ?, ?, ?)
                """, id, churchId, name, isMain);
        return id;
    }

    private UUID insertLegacyFamily(UUID churchId, String name) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                INSERT INTO membership.families
                    (id, church_id, name, created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                """, id, churchId, name);
        return id;
    }
}
