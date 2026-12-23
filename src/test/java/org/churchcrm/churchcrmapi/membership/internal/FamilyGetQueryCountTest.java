package org.churchcrm.churchcrmapi.membership.internal;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.churchcrm.churchcrmapi.membership.FamilyDto;
import org.churchcrm.churchcrmapi.membership.PersonDto;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyRepository;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyService;
import org.churchcrm.churchcrmapi.membership.internal.people.Person;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonMembershipInfo;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonName;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonRepository;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatusRepository;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
class FamilyGetQueryCountTest {

    @Autowired
    private FamilyService service;

    @Autowired
    private FamilyRepository familyRepository;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private MembershipStatusRepository membershipStatusRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private EntityManager entityManager;

    @Test
    void getByIdLoadsFamilyAndOrderedRosterWithLabelsInOneQuery() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "member", "Member", true);
        createStatus(churchId, "guest", "Guest", false);
        createRole(churchId, "guide", "Guide", 5, true);
        createRole(churchId, "elder", "Elder", 1, false);
        createPerson(churchId, familyId, "John", "Doe", "guide", "member");
        createPerson(churchId, familyId, "Jane", "Doe", "elder", "guest");
        entityManager.clear();

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        FamilyDto family = service.getById(familyId, churchId);

        assertThat(family.people()).hasSize(2);
        assertThat(family.people()).extracting(PersonDto::familyRole)
                .containsExactly("elder", "guide");
        assertThat(family.people()).extracting(PersonDto::familyRoleLabel)
                .containsExactly("Elder", "Guide");
        assertThat(family.people()).extracting(person -> person.membershipInfo().statusLabel())
                .containsExactly("Guest", "Member");
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    private UUID createFamily(UUID churchId, String name) {
        Family family = new Family();
        family.setChurchId(churchId);
        family.setCongregationId(UUID.randomUUID());
        family.setName(name);
        return familyRepository.saveAndFlush(family).getId();
    }

    private void createStatus(UUID churchId, String code, String label, boolean active) {
        MembershipStatus status = new MembershipStatus();
        status.setChurchId(churchId);
        status.setCode(code);
        status.setLabel(label);
        status.setSortOrder(0);
        status.setIsDefault(false);
        status.setActive(active);
        membershipStatusRepository.saveAndFlush(status);
    }

    private void createRole(
            UUID churchId, String code, String label, int sortOrder, boolean active) {
        jdbcTemplate.update("""
                INSERT INTO membership.family_roles
                    (id, church_id, code, label, sort_order, active)
                VALUES (?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID(), churchId, code, label, sortOrder, active);
    }

    private void createPerson(
            UUID churchId,
            UUID familyId,
            String firstName,
            String lastName,
            String familyRole,
            String statusCode) {
        Person person = new Person();
        person.setChurchId(churchId);
        person.setFamilyId(familyId);
        person.setName(new PersonName(firstName, null, lastName));
        person.setFamilyRole(familyRole);
        person.setMembershipInfo(new PersonMembershipInfo(statusCode, null, null, null));
        personRepository.saveAndFlush(person);
    }
}
