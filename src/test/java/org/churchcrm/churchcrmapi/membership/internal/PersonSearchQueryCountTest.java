package org.churchcrm.churchcrmapi.membership.internal;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import org.churchcrm.churchcrmapi.membership.PersonListItemDto;
import org.churchcrm.churchcrmapi.membership.PersonSearchFilter;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyRepository;
import org.churchcrm.churchcrmapi.membership.internal.people.*;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRole;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleRepository;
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
    private FamilyRoleRepository familyRoleRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private EntityManager entityManager;

    @Test
    void queryCountDoesNotGrowWithPageSize() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe Family");
        createStatus(churchId, "member", "Member");
        createRole(churchId, "husband", "Husband", 0);
        createRole(churchId, "wife", "Wife", 1);
        createRole(churchId, "child", "Child", 2);
        createRole(churchId, "other", "Other", 3);
        String[] roles = {"husband", "wife", "child", "other"};
        for (int index = 0; index < 6; index++) {
            createPerson(churchId, familyId, "Person" + index, roles[index % roles.length], "member");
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
        var largePage = service.search(
                new PersonSearchFilter(null, null, null, null),
                PageRequest.of(0, 6),
                churchId);
        long largePageQueries = statistics.getPrepareStatementCount();

        assertThat(smallPageQueries).isEqualTo(2);
        assertThat(largePageQueries).isEqualTo(smallPageQueries);
        assertThat(largePage.content()).hasSize(6);
        assertThat(largePage.content()).extracting(PersonListItemDto::familyRoleLabel)
                .contains("Husband", "Wife", "Child", "Other");
    }

    private UUID createFamily(UUID churchId, String name) {
        Family family = new Family();
        family.setChurchId(churchId);
        family.setCongregationId(UUID.randomUUID());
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

    private void createRole(UUID churchId, String code, String label, int sortOrder) {
        FamilyRole role = new FamilyRole();
        role.setChurchId(churchId);
        role.setCode(code);
        role.setLabel(label);
        role.setSortOrder(sortOrder);
        role.setActive(true);
        familyRoleRepository.saveAndFlush(role);
    }

    private void createPerson(
            UUID churchId, UUID familyId, String lastName, String familyRole, String statusCode) {
        Person person = new Person();
        person.setChurchId(churchId);
        person.setFamilyId(familyId);
        person.setName(new PersonName(null, null, lastName));
        person.setFamilyRole(familyRole);
        person.setMembershipInfo(new PersonMembershipInfo(statusCode, null, null, null));
        personRepository.saveAndFlush(person);
    }
}
