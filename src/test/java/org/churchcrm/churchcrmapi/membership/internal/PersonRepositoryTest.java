package org.churchcrm.churchcrmapi.membership.internal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
    private FamilyRepository familyRepository;

    @Autowired
    private MembershipStatusRepository membershipStatusRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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

    private LocalDate toLocalDate(Object value) {
        return ((java.sql.Date) value).toLocalDate();
    }

    private UUID createFamily(UUID churchId, String name) {
        Family family = new Family();
        family.setChurchId(churchId);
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

    private Person person(UUID churchId, UUID familyId, String statusCode) {
        Person person = new Person();
        person.setChurchId(churchId);
        person.setFamilyId(familyId);
        person.setName(new PersonName("Jane", null, "Doe"));
        person.setFamilyRole("wife");
        person.setMembershipInfo(new PersonMembershipInfo(statusCode, null, null, null));
        return person;
    }
}
