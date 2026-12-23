package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.membership.FamilySearchFilter;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyMapper;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyRepository;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilyRosterSort;
import org.churchcrm.churchcrmapi.membership.internal.people.Person;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class FamilyRepositoryTest {

    @Autowired
    private FamilyRepository repository;

    @Autowired
    private FamilyMapper mapper;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private jakarta.persistence.EntityManager entityManager;

    @Test
    void uniqueIndexRejectsDuplicateNameCaseInsensitively() {
        UUID churchId = UUID.randomUUID();
        repository.saveAndFlush(family(churchId, "Doe"));

        assertThatThrownBy(() -> repository.saveAndFlush(family(churchId, "doe")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameNameIsAllowedInAnotherChurch() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        repository.saveAndFlush(family(churchX, "Doe"));

        assertThatCode(() -> repository.saveAndFlush(family(churchY, "Doe")))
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
                  AND tc.table_name = 'families'
                  AND kcu.column_name = 'church_id'
                """, Integer.class);

        assertThat(foreignKeyCount).isZero();
    }

    @Test
    void migrationCreatesExpectedColumnsAndIndexes() {
        List<String> columns = jdbcTemplate.queryForList("""
                SELECT column_name
                FROM information_schema.columns
                WHERE table_schema = 'membership'
                  AND table_name = 'families'
                """, String.class);

        assertThat(columns).contains(
                "id", "church_id", "congregation_id", "name", "line1", "line2", "city", "state", "country",
                "postal_code", "wedding_date", "created_at", "updated_at", "created_by", "updated_by");

        Integer indexCount = jdbcTemplate.queryForObject("""
                SELECT count(*)
                FROM pg_indexes
                WHERE schemaname = 'membership'
                  AND tablename = 'families'
                  AND indexname IN (
                      'idx_families_church_id',
                      'idx_families_unique_name_per_church',
                      'idx_families_congregation_id')
                """, Integer.class);

        assertThat(indexCount).isEqualTo(3);
    }

    @Test
    void existsByNameExcludingSelfIsChurchScopedAndExcludesGivenId() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        Family doe = repository.saveAndFlush(family(churchX, "Doe"));
        Family smith = repository.saveAndFlush(family(churchX, "Smith"));
        repository.saveAndFlush(family(churchY, "Jones"));

        assertThat(repository.existsByChurchIdAndNameIgnoreCaseAndIdNot(
                churchX, "smith", doe.getId())).isTrue();
        assertThat(repository.existsByChurchIdAndNameIgnoreCaseAndIdNot(
                churchX, "DOE", doe.getId())).isFalse();
        assertThat(repository.existsByChurchIdAndNameIgnoreCaseAndIdNot(
                churchX, "jones", smith.getId())).isFalse();
        assertThat(repository.existsByChurchIdAndNameIgnoreCaseAndIdNot(
                churchY, "smith", doe.getId())).isFalse();
    }

    @Test
    void findByChurchIdAndIdIsScopedToChurch() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        Family family = repository.saveAndFlush(family(churchX, "Doe"));

        assertThat(repository.findByChurchIdAndId(churchX, family.getId()))
                .contains(family);
        assertThat(repository.findByChurchIdAndId(churchY, family.getId())).isEmpty();
    }

    @Test
    void searchIsChurchScopedAndFiltersByName() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        repository.saveAndFlush(family(churchX, "Doe Family"));
        repository.saveAndFlush(family(churchX, "Smith Family"));
        repository.saveAndFlush(family(churchY, "Doe Family"));

        Page<Family> page = repository.findAll(
                mapper.toSpecification(new FamilySearchFilter("Doe Family"), churchX),
                PageRequest.of(0, 20, Sort.by("name", "id")));

        assertThat(page.getContent()).extracting(Family::getName)
                .containsExactly("Doe Family");
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getTotalPages()).isEqualTo(1);
    }

    @Test
    void searchPaginatesAndSortsByNameAscending() {
        UUID churchId = UUID.randomUUID();
        repository.saveAndFlush(family(churchId, "Zeta"));
        repository.saveAndFlush(family(churchId, "Alpha"));
        repository.saveAndFlush(family(churchId, "Beta"));

        Page<Family> firstPage = repository.findAll(
                mapper.toSpecification(new FamilySearchFilter(null), churchId),
                PageRequest.of(0, 2, Sort.by("name", "id")));

        assertThat(firstPage.getContent()).extracting(Family::getName)
                .containsExactly("Alpha", "Beta");
        assertThat(firstPage.getTotalElements()).isEqualTo(3);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.isFirst()).isTrue();
        assertThat(firstPage.isLast()).isFalse();

        Page<Family> secondPage = repository.findAll(
                mapper.toSpecification(new FamilySearchFilter(null), churchId),
                PageRequest.of(1, 2, Sort.by("name", "id")));

        assertThat(secondPage.getContent()).extracting(Family::getName)
                .containsExactly("Zeta");
        assertThat(secondPage.isLast()).isTrue();
    }

    @Test
    void batchFamilyLookupIsScopedToChurch() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        Family familyX = repository.saveAndFlush(family(churchX, "Doe"));
        Family familyY = repository.saveAndFlush(family(churchY, "Smith"));

        assertThat(repository.findByChurchIdAndIdIn(churchX, List.of(familyX.getId(), familyY.getId())))
                .extracting(Family::getId)
                .containsExactly(familyX.getId());
    }

    @Test
    void rosterQueryIsChurchScopedAndUsesRoleOrderThenNameAndId() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        UUID familyId = repository.saveAndFlush(family(churchX, "Doe")).getId();
        saveStatus(churchX, "member");
        saveRole(churchX, "early", "Early", 10);
        saveRole(churchX, "late", "Late", 20);
        saveStatus(churchY, "member");
        saveRole(churchY, "early", "Early", 10);

        UUID lastRoleFirstId = uuid(1);
        UUID earlyAmyFirstId = uuid(2);
        UUID earlyAmySecondId = uuid(3);
        UUID earlyZoeId = uuid(4);
        UUID lateAaronId = uuid(5);
        savePerson(lateAaronId, churchX, familyId, "Adams", "Aaron", "late");
        savePerson(earlyZoeId, churchX, familyId, "Doe", "Zoe", "early");
        savePerson(earlyAmySecondId, churchX, familyId, "Doe", "Amy", "early");
        savePerson(earlyAmyFirstId, churchX, familyId, "Doe", "Amy", "early");
        savePerson(lastRoleFirstId, churchX, familyId, "Adams", "Zoe", "early");

        List<Person> roster = personRepository.findByChurchIdAndFamilyId(
                churchX, familyId, FamilyRosterSort.ORDER);

        assertThat(roster).extracting(Person::getId)
                .containsExactly(
                        lastRoleFirstId,
                        earlyAmyFirstId,
                        earlyAmySecondId,
                        earlyZoeId,
                        lateAaronId);
        assertThat(roster).extracting(Person::getFamilyRole)
                .containsExactly("early", "early", "early", "early", "late");
        assertThat(personRepository.findByChurchIdAndFamilyId(
                churchY, familyId, FamilyRosterSort.ORDER)).isEmpty();
    }

    @Test
    void findByChurchIdAndIdLoadsOrderedRosterWithEntityGraph() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = repository.saveAndFlush(family(churchId, "Doe")).getId();
        saveStatus(churchId, "member");
        saveRole(churchId, "early", "Early", 10);
        saveRole(churchId, "late", "Late", 20);
        UUID lateId = uuid(11);
        UUID earlyId = uuid(10);
        savePerson(lateId, churchId, familyId, "Adams", "Aaron", "late");
        savePerson(earlyId, churchId, familyId, "Doe", "Zoe", "early");
        entityManager.clear();

        Family loaded = repository.findByChurchIdAndId(
                churchId, familyId, FamilyRosterSort.FAMILY_ORDER).orElseThrow();

        assertThat(loaded.getPeople()).extracting(Person::getId)
                .containsExactly(earlyId, lateId);
    }

    private void saveStatus(UUID churchId, String code) {
        jdbcTemplate.update("""
                INSERT INTO membership.membership_statuses
                    (id, church_id, code, label, sort_order, is_default, active)
                VALUES (?, ?, ?, ?, 0, false, true)
                """, UUID.randomUUID(), churchId, code, code);
    }

    private void saveRole(UUID churchId, String code, String label, int sortOrder) {
        jdbcTemplate.update("""
                INSERT INTO membership.family_roles
                    (id, church_id, code, label, sort_order, active)
                VALUES (?, ?, ?, ?, ?, true)
                """, UUID.randomUUID(), churchId, code, label, sortOrder);
    }

    private void savePerson(
            UUID id,
            UUID churchId,
            UUID familyId,
            String lastName,
            String firstName,
            String familyRole) {
        jdbcTemplate.update("""
                INSERT INTO membership.people
                    (id, church_id, family_id, last_name, first_name, family_role, status_code)
                VALUES (?, ?, ?, ?, ?, ?, 'member')
                """, id, churchId, familyId, lastName, firstName, familyRole);
    }

    private UUID uuid(int value) {
        return UUID.fromString("00000000-0000-0000-0000-%012d".formatted(value));
    }

    private Family family(UUID churchId, String name) {
        var family = new Family();
        family.setChurchId(churchId);
        family.setCongregationId(UUID.randomUUID());
        family.setName(name);
        return family;
    }
}
