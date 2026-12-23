package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRole;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class FamilyRoleRepositoryTest {

    @Autowired
    private FamilyRoleRepository repository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void seedDefaultsInsertsFourSystemAuditedRolesIdempotently() {
        UUID churchId = UUID.randomUUID();

        assertThat(repository.seedDefaults(churchId)).isEqualTo(4);

        var roles = repository.findByChurchIdOrderBySortOrderAsc(churchId);
        assertThat(roles).hasSize(4);
        assertThat(roles).extracting(FamilyRole::getCode)
                .containsExactly("husband", "wife", "child", "other");
        assertThat(roles).extracting(FamilyRole::getLabel)
                .containsExactly("Husband", "Wife", "Child", "Other");
        assertThat(roles).extracting(FamilyRole::getSortOrder)
                .containsExactly(0, 1, 2, 3);
        assertThat(roles).allSatisfy(role -> {
            assertThat(role.getActive()).isTrue();
            assertThat(role.getAudit().getCreatedBy()).isEqualTo("system");
            assertThat(role.getAudit().getUpdatedBy()).isEqualTo("system");
            assertThat(role.getAudit().getCreatedAt()).isNotNull();
            assertThat(role.getAudit().getUpdatedAt()).isNotNull();
        });

        assertThat(repository.seedDefaults(churchId)).isZero();
        assertThat(repository.findByChurchIdOrderBySortOrderAsc(churchId)).hasSize(4);
    }

    @Test
    void uniqueIndexRejectsDuplicateCodeCaseInsensitively() {
        UUID churchId = UUID.randomUUID();
        repository.saveAndFlush(role(churchId, "husband", "Husband", 0));

        assertThatThrownBy(() -> repository.saveAndFlush(role(churchId, "Husband", "Husband 2", 1)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameCodeIsAllowedInAnotherChurch() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        repository.saveAndFlush(role(churchX, "husband", "Husband", 0));

        assertThatCode(() -> repository.saveAndFlush(role(churchY, "husband", "Husband", 0)))
                .doesNotThrowAnyException();
    }

    @Test
    void listingIsChurchScopedOrderedBySortOrderIncludingInactive() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        repository.saveAndFlush(role(churchX, "late", "Late", 30));
        repository.saveAndFlush(role(churchX, "early", "Early", 0));
        repository.saveAndFlush(role(churchX, "middle", "Middle", 10));
        var inactive = role(churchX, "inactive", "Inactive", 20);
        inactive.setActive(false);
        repository.saveAndFlush(inactive);
        repository.saveAndFlush(role(churchY, "other_church", "Other Church", 5));

        assertThat(repository.findByChurchIdOrderBySortOrderAsc(churchX))
                .extracting(FamilyRole::getCode)
                .containsExactly("early", "middle", "inactive", "late");
    }

    @Test
    void lookupsAreChurchScopedAndActiveLookupExcludesInactive() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        FamilyRole active = repository.saveAndFlush(role(churchX, "husband", "Husband", 0));
        FamilyRole inactive = role(churchX, "retired", "Retired", 40);
        inactive.setActive(false);
        repository.saveAndFlush(inactive);

        assertThat(repository.findByChurchIdAndId(churchX, active.getId())).contains(active);
        assertThat(repository.findByChurchIdAndId(churchY, active.getId())).isEmpty();
        assertThat(repository.findByChurchIdAndCodeAndActiveTrue(churchX, "husband")).contains(active);
        assertThat(repository.findByChurchIdAndCodeAndActiveTrue(churchX, "retired")).isEmpty();
        assertThat(repository.findByChurchIdAndCodeAndActiveTrue(churchY, "husband")).isEmpty();
        assertThat(repository.existsByChurchIdAndCodeIgnoreCase(churchX, "HUSBAND")).isTrue();
        assertThat(repository.existsByChurchIdAndCodeIgnoreCase(churchY, "husband")).isFalse();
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

    private FamilyRole role(UUID churchId, String code, String label, int sortOrder) {
        var role = new FamilyRole();
        role.setChurchId(churchId);
        role.setCode(code);
        role.setLabel(label);
        role.setSortOrder(sortOrder);
        role.setActive(true);
        return role;
    }
}
