package org.churchcrm.churchcrmapi.membership.internal;

import jakarta.persistence.EntityManager;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyRepository;
import org.churchcrm.churchcrmapi.membership.internal.people.*;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatusRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.churchcrm.churchcrmapi.membership.PersonSearchFilter;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class PersonRepositoryTest {

    @Autowired
    private PersonRepository repository;

    @Autowired
    private PersonMapper mapper;

    @Autowired
    private FamilyRepository familyRepository;

    @Autowired
    private MembershipStatusRepository membershipStatusRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Test
    void lookupsAreScopedToChurchAndFamily() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        UUID familyX = createFamily(churchX, "Doe");
        createStatus(churchX, "member");
        Person person = repository.saveAndFlush(person(churchX, familyX, "member"));

        assertThat(repository.findByChurchIdAndFamilyId(churchX, familyX))
                .extracting(Person::getId)
                .containsExactly(person.getId());
        assertThat(repository.findByChurchIdAndFamilyId(churchY, familyX)).isEmpty();
        assertThat(repository.countByChurchIdAndFamilyId(churchX, familyX)).isEqualTo(1);
        assertThat(repository.countByChurchIdAndFamilyId(churchY, familyX)).isZero();
    }

    @Test
    void statusLookupIsScopedToChurch() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        UUID familyX = createFamily(churchX, "Doe");
        createStatus(churchX, "member");
        createStatus(churchY, "member");
        Person person = repository.saveAndFlush(person(churchX, familyX, "member"));

        assertThat(repository.findByChurchIdAndMembershipInfoStatusCode(churchX, "member"))
                .extracting(Person::getId)
                .containsExactly(person.getId());
        assertThat(repository.findByChurchIdAndMembershipInfoStatusCode(churchY, "member")).isEmpty();
    }

    @Test
    void savesAllPersonColumnsIncludingSocialNetworksJsonb() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe");
        createStatus(churchId, "member");
        Person person = person(churchId, familyId, "member");
        person.setName(new PersonName("Jane", "Ann", "Doe"));
        person.setDateOfBirth(LocalDate.of(1985, 4, 12));
        person.setContactInfo(new PersonContactInfo(
                "+1 555 0100", "+1 555 0101", "+1 555 0102", "jane.doe@example.com",
                Map.of("facebook", "jane.doe", "instagram", "janedoe")));
        person.setMembershipInfo(new PersonMembershipInfo(
                "member",
                LocalDate.of(2000, 1, 1),
                LocalDate.of(2010, 6, 20),
                LocalDate.of(2019, 1, 1)));

        Person saved = repository.saveAndFlush(person);

        Map<String, Object> row = jdbcTemplate.queryForMap("""
                SELECT last_name, first_name, middle_name, family_role, date_of_birth,
                       cell_phone, home_phone, work_phone, email, social_networks::text AS social_networks,
                       status_code, baptism_date, membership_date, friend_date,
                       created_at, updated_at, created_by, updated_by
                FROM membership.people
                WHERE id = ?
                """, saved.getId());

        assertThat(row.get("last_name")).isEqualTo("Doe");
        assertThat(row.get("first_name")).isEqualTo("Jane");
        assertThat(row.get("middle_name")).isEqualTo("Ann");
        assertThat(row.get("family_role")).isEqualTo("wife");
        assertThat(toLocalDate(row.get("date_of_birth"))).isEqualTo(LocalDate.of(1985, 4, 12));
        assertThat(row.get("cell_phone")).isEqualTo("+1 555 0100");
        assertThat(row.get("home_phone")).isEqualTo("+1 555 0101");
        assertThat(row.get("work_phone")).isEqualTo("+1 555 0102");
        assertThat(row.get("email")).isEqualTo("jane.doe@example.com");
        assertThat((String) row.get("social_networks"))
                .contains("\"facebook\"")
                .contains("\"jane.doe\"")
                .contains("\"instagram\"")
                .contains("\"janedoe\"");
        assertThat(row.get("status_code")).isEqualTo("member");
        assertThat(toLocalDate(row.get("baptism_date"))).isEqualTo(LocalDate.of(2000, 1, 1));
        assertThat(toLocalDate(row.get("membership_date"))).isEqualTo(LocalDate.of(2010, 6, 20));
        assertThat(toLocalDate(row.get("friend_date"))).isEqualTo(LocalDate.of(2019, 1, 1));
        assertThat(row.get("created_at")).isNotNull();
        assertThat(row.get("updated_at")).isNotNull();
    }

    @Test
    void socialNetworksRoundTripThroughJsonb() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe");
        createStatus(churchId, "member");
        Person person = person(churchId, familyId, "member");
        person.setContactInfo(new PersonContactInfo(
                null, null, null, null,
                Map.of("facebook", "jane.doe", "instagram", "janedoe")));

        Person saved = repository.saveAndFlush(person);

        Person reloaded = repository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getContactInfo().getSocialNetworks())
                .containsEntry("facebook", "jane.doe")
                .containsEntry("instagram", "janedoe");
    }

    @Test
    void findByChurchIdAndIdIsScopedToChurch() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        UUID familyId = createFamily(churchX, "Doe");
        createStatus(churchX, "member");
        Person person = repository.saveAndFlush(person(churchX, familyId, "member"));

        assertThat(repository.findByChurchIdAndId(churchX, person.getId()))
                .contains(person);
        assertThat(repository.findByChurchIdAndId(churchY, person.getId())).isEmpty();

        entityManager.clear();
        Person loaded = repository.findByChurchIdAndId(churchX, person.getId()).orElseThrow();
        assertThat(loaded.getFamilyRole()).isEqualTo("wife");
        assertThat(loaded.getFamilyRoleConfig()).isNotNull();
        assertThat(loaded.getFamilyRoleConfig().getLabel()).isEqualTo("Wife");
        assertThat(loaded.getFamily()).isNotNull();
        assertThat(loaded.getMembershipStatus()).isNotNull();
    }

    @Test
    void searchMatchesFirstNameCaseInsensitivelyAndIsChurchScoped() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        UUID familyX = createFamily(churchX, "Doe");
        UUID familyY = createFamily(churchY, "Other");
        createStatus(churchX, "member");
        createStatus(churchY, "member");
        Person jane = repository.saveAndFlush(positionedPerson(
                churchX, familyX, "Jane", "Ann", "Doe", "wife", "member"));
        repository.saveAndFlush(positionedPerson(
                churchX, familyX, "John", "Robert", "Smith", "husband", "member"));
        repository.saveAndFlush(positionedPerson(
                churchY, familyY, "Jane", "Ann", "Doe", "wife", "member"));

        Page<Person> byFirstName = repository.findAll(
                mapper.toSpecification(
                        new PersonSearchFilter("JANE", null, null, null), churchX),
                PageRequest.of(0, 20, Sort.by("name.lastName", "id")));
        assertThat(byFirstName.getContent()).extracting(Person::getId)
                .containsExactly(jane.getId());

        Page<Person> byFirstNameFragment = repository.findAll(
                mapper.toSpecification(
                        new PersonSearchFilter("an", null, null, null), churchX),
                PageRequest.of(0, 20, Sort.by("name.lastName", "id")));
        assertThat(byFirstNameFragment.getContent()).extracting(Person::getId)
                .containsExactly(jane.getId());
    }

    @Test
    void searchFiltersByFamilyFamilyRoleAndStatusCode() {
        UUID churchId = UUID.randomUUID();
        UUID familyA = createFamily(churchId, "Doe");
        UUID familyB = createFamily(churchId, "Smith");
        createStatus(churchId, "member");
        createStatus(churchId, "guest");
        Person wife = repository.saveAndFlush(positionedPerson(
                churchId, familyA, "Jane", null, "Doe", "wife", "member"));
        Person husband = repository.saveAndFlush(positionedPerson(
                churchId, familyB, "John", null, "Smith", "husband", "guest"));
        Person child = repository.saveAndFlush(positionedPerson(
                churchId, familyA, "Amy", null, "Doe", "child", "member"));

        Page<Person> byFamily = repository.findAll(
                mapper.toSpecification(
                        new PersonSearchFilter(null, familyA, null, null), churchId),
                PageRequest.of(0, 20, Sort.by("name.lastName", "id")));
        assertThat(byFamily.getContent()).extracting(Person::getId)
                .containsExactlyInAnyOrder(wife.getId(), child.getId());

        Page<Person> byRole = repository.findAll(
                mapper.toSpecification(
                        new PersonSearchFilter(null, null, "husband", null), churchId),
                PageRequest.of(0, 20, Sort.by("name.lastName", "id")));
        assertThat(byRole.getContent()).extracting(Person::getId)
                .containsExactly(husband.getId());

        Page<Person> byStatus = repository.findAll(
                mapper.toSpecification(
                        new PersonSearchFilter(null, null, null, "member"), churchId),
                PageRequest.of(0, 20, Sort.by("name.lastName", "id")));
        assertThat(byStatus.getContent()).extracting(Person::getId)
                .containsExactlyInAnyOrder(wife.getId(), child.getId());
    }

    @Test
    void searchSortsByLastNameThenFirstNameWithIdTieBreak() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe");
        createStatus(churchId, "member");
        Person zoeAdams = repository.saveAndFlush(positionedPerson(
                churchId, familyId, "Zoe", null, "Adams", "child", "member"));
        Person amyDoe = repository.saveAndFlush(positionedPerson(
                churchId, familyId, "Amy", null, "Doe", "child", "member"));
        Person johnDoe = repository.saveAndFlush(positionedPerson(
                churchId, familyId, "John", null, "Doe", "husband", "member"));

        Page<Person> page = repository.findAll(
                mapper.toSpecification(
                        new PersonSearchFilter(null, null, null, null), churchId),
                PageRequest.of(0, 20, Sort.by("name.lastName", "name.firstName", "id")));

        assertThat(page.getContent()).extracting(Person::getId)
                .containsExactly(zoeAdams.getId(), amyDoe.getId(), johnDoe.getId());
    }

    @Test
    void searchPaginatesResults() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe");
        createStatus(churchId, "member");
        repository.saveAndFlush(positionedPerson(
                churchId, familyId, "Amy", null, "Doe", "child", "member"));
        repository.saveAndFlush(positionedPerson(
                churchId, familyId, "John", null, "Doe", "husband", "member"));
        repository.saveAndFlush(positionedPerson(
                churchId, familyId, "Zoe", null, "Doe", "child", "member"));

        Page<Person> firstPage = repository.findAll(
                mapper.toSpecification(
                        new PersonSearchFilter(null, null, null, null), churchId),
                PageRequest.of(0, 2, Sort.by("name.firstName", "id")));

        assertThat(firstPage.getContent()).extracting(Person::getName)
                .extracting(PersonName::getFirstName)
                .containsExactly("Amy", "John");
        assertThat(firstPage.getTotalElements()).isEqualTo(3);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.isLast()).isFalse();
    }

    @Test
    void searchReturnsEmptyForUnknownStatusAndCrossChurchFamily() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        createFamily(churchX, "Doe");
        UUID familyY = createFamily(churchY, "Other");
        createStatus(churchX, "member");
        repository.saveAndFlush(person(churchX, createFamily(churchX, "Smith"), "member"));

        Page<Person> unknownStatus = repository.findAll(
                mapper.toSpecification(
                        new PersonSearchFilter(null, null, null, "missing"), churchX),
                PageRequest.of(0, 20, Sort.by("name.lastName", "id")));
        assertThat(unknownStatus.getContent()).isEmpty();

        Page<Person> crossChurchFamily = repository.findAll(
                mapper.toSpecification(
                        new PersonSearchFilter(null, familyY, null, null), churchX),
                PageRequest.of(0, 20, Sort.by("name.lastName", "id")));
        assertThat(crossChurchFamily.getContent()).isEmpty();

        Page<Person> unknownRole = repository.findAll(
                mapper.toSpecification(
                        new PersonSearchFilter(null, null, "missing", null), churchX),
                PageRequest.of(0, 20, Sort.by("name.lastName", "id")));
        assertThat(unknownRole.getContent()).isEmpty();
    }

    @Test
    void loadedPersonHydratesFamilyAndStatusAssociations() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe");
        createStatus(churchId, "member");
        Person saved = repository.saveAndFlush(person(churchId, familyId, "member"));
        entityManager.clear();

        Person loaded = repository.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getFamily()).isNotNull();
        assertThat(loaded.getFamily().getName()).isEqualTo("Doe");
        assertThat(loaded.getMembershipStatus()).isNotNull();
        assertThat(loaded.getMembershipStatus().getCode()).isEqualTo("member");
        assertThat(loaded.getFamilyRoleConfig()).isNotNull();
        assertThat(loaded.getFamilyRoleConfig().getCode()).isEqualTo("wife");
        assertThat(loaded.getFamilyRoleConfig().getLabel()).isEqualTo("Wife");
    }

    private Person positionedPerson(
            UUID churchId,
            UUID familyId,
            String firstName,
            String middleName,
            String lastName,
            String familyRole,
            String statusCode) {
        ensureRole(churchId, familyRole);
        Person person = new Person();
        person.setChurchId(churchId);
        person.setFamilyId(familyId);
        person.setName(new PersonName(firstName, middleName, lastName));
        person.setFamilyRole(familyRole);
        person.setMembershipInfo(new PersonMembershipInfo(statusCode, null, null, null));
        return person;
    }

    private LocalDate toLocalDate(Object value) {
        return ((java.sql.Date) value).toLocalDate();
    }

    private UUID createFamily(UUID churchId, String name) {
        Family family = new Family();
        family.setChurchId(churchId);
        family.setCongregationId(UUID.randomUUID());
        family.setName(name);
        return familyRepository.saveAndFlush(family).getId();
    }

    private void createStatus(UUID churchId, String code) {
        MembershipStatus status = new MembershipStatus();
        status.setChurchId(churchId);
        status.setCode(code);
        status.setLabel(code);
        status.setSortOrder(0);
        status.setIsDefault(false);
        status.setActive(true);
        membershipStatusRepository.saveAndFlush(status);
    }

    private void ensureRole(UUID churchId, String code) {
        String label = switch (code) {
            case "husband" -> "Husband";
            case "wife" -> "Wife";
            case "child" -> "Child";
            default -> "Other";
        };
        int sortOrder = switch (code) {
            case "husband" -> 0;
            case "wife" -> 1;
            case "child" -> 2;
            default -> 3;
        };
        jdbcTemplate.update("""
                INSERT INTO membership.family_roles
                    (id, church_id, code, label, sort_order, active,
                     created_at, updated_at, created_by, updated_by)
                VALUES (?, ?, ?, ?, ?, true, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'test', 'test')
                ON CONFLICT DO NOTHING
                """, UUID.randomUUID(), churchId, code, label, sortOrder);
    }

    private Person person(UUID churchId, UUID familyId, String statusCode) {
        ensureRole(churchId, "wife");
        Person person = new Person();
        person.setChurchId(churchId);
        person.setFamilyId(familyId);
        person.setName(new PersonName("Jane", null, "Doe"));
        person.setFamilyRole("wife");
        person.setMembershipInfo(new PersonMembershipInfo(statusCode, null, null, null));
        return person;
    }
}
