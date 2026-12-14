package org.churchcrm.churchcrmapi.membership.internal;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.churchcrm.churchcrmapi.membership.FamilyDto;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyRepository;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyService;
import org.churchcrm.churchcrmapi.membership.internal.people.FamilyRole;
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
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private EntityManager entityManager;

    @Test
    void getByIdLoadsFamilyRosterAndStatusLabelsInOneQuery() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "member", "Member");
        createStatus(churchId, "guest", "Guest");
        createPerson(churchId, familyId, "John", "Doe", "husband", "member");
        createPerson(churchId, familyId, "Jane", "Doe", "wife", "guest");
        entityManager.clear();

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        FamilyDto family = service.getById(familyId, churchId);

        assertThat(family.people()).hasSize(2);
        assertThat(family.people()).extracting(person -> person.membershipInfo().statusLabel())
                .containsExactly("Member", "Guest");
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    private UUID createFamily(UUID churchId, String name) {
        Family family = new Family();
        family.setChurchId(churchId);
        family.setName(name);
        return familyRepository.saveAndFlush(family).getId();
    }

    private void createStatus(UUID churchId, String code, String label) {
        MembershipStatus status = new MembershipStatus();
        status.setChurchId(churchId);
        status.setCode(code);
        status.setLabel(label);
        status.setSortOrder(0);
        status.setIsDefault(false);
        status.setActive(true);
        membershipStatusRepository.saveAndFlush(status);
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
        person.setFamilyRole(FamilyRole.fromCode(familyRole));
        person.setMembershipInfo(new PersonMembershipInfo(statusCode, null, null, null));
        personRepository.saveAndFlush(person);
    }
}
