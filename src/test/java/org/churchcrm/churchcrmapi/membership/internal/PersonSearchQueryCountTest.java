package org.churchcrm.churchcrmapi.membership.internal;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.churchcrm.churchcrmapi.membership.PersonSearchFilter;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyRepository;
import org.churchcrm.churchcrmapi.membership.internal.people.*;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatusRepository;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
@TestPropertySource(properties = {
        "spring.jpa.properties.hibernate.generate_statistics=true"
})
class PersonSearchQueryCountTest {

    @Autowired
    private PersonService service;

    @Autowired
    private PersonRepository personRepository;

    @Autowired
    private FamilyRepository familyRepository;

    @Autowired
    private MembershipStatusRepository membershipStatusRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private EntityManager entityManager;

    @Test
    void queryCountDoesNotGrowWithPageSize() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "member", "Member");
        for (int index = 0; index < 6; index++) {
            createPerson(churchId, familyId, "Person" + index, "member");
        }
        entityManager.clear();

        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        service.search(
                new PersonSearchFilter(null, null, null, null),
                PageRequest.of(0, 1),
                churchId);
        statistics.clear();
        service.search(
                new PersonSearchFilter(null, null, null, null),
                PageRequest.of(0, 1),
                churchId);
        long smallPageQueries = statistics.getPrepareStatementCount();

        statistics.clear();
        service.search(
                new PersonSearchFilter(null, null, null, null),
                PageRequest.of(0, 6),
                churchId);
        long largePageQueries = statistics.getPrepareStatementCount();

        assertThat(smallPageQueries).isEqualTo(2);
        assertThat(largePageQueries).isEqualTo(smallPageQueries);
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

    private void createPerson(UUID churchId, UUID familyId, String lastName, String statusCode) {
        Person person = new Person();
        person.setChurchId(churchId);
        person.setFamilyId(familyId);
        person.setName(new PersonName(null, null, lastName));
        person.setFamilyRole(FamilyRole.OTHER);
        person.setMembershipInfo(new PersonMembershipInfo(statusCode, null, null, null));
        personRepository.saveAndFlush(person);
    }
}
