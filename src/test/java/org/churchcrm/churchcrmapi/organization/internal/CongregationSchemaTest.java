package org.churchcrm.churchcrmapi.organization.internal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class CongregationSchemaTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void partialUniqueIndexRejectsSecondMainCongregationForChurch() {
        UUID churchId = insertChurch();
        insertCongregation(churchId, "Main", true);

        assertThatThrownBy(() -> insertCongregation(churchId, "Second Main", true))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void creatingNonMainCongregationLeavesExistingMainUnchanged() {
        UUID churchId = insertChurch();
        UUID mainId = insertCongregation(churchId, "Main", true);

        UUID nonMainId = insertCongregation(churchId, "North Campus", false);

        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_main FROM organization.congregations WHERE id = ?",
                Boolean.class, mainId)).isTrue();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT is_main FROM organization.congregations WHERE id = ?",
                Boolean.class, nonMainId)).isFalse();
        assertThat(jdbcTemplate.queryForObject(
                "SELECT count(*) FROM organization.congregations WHERE church_id = ? AND is_main = true",
                Integer.class, churchId)).isEqualTo(1);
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
}
