package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.membership.CreatePersonDto;
import org.churchcrm.churchcrmapi.membership.PersonMembershipInfoDto;
import org.churchcrm.churchcrmapi.membership.PersonNameDto;
import org.churchcrm.churchcrmapi.utils.TestAuditingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ApplicationModuleTest
@Import(TestAuditingConfig.class)
@Transactional
class PersonStatusAvailabilityModuleTest {

    @Autowired
    private PersonService personService;

    @Autowired
    private MembershipStatusSeeder seeder;

    @Autowired
    private MembershipStatusRepository membershipStatusRepository;

    @Autowired
    private FamilyRepository familyRepository;

    @Test
    void newChurchGetsDefaultsBeforeStatusResolution() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe");

        var result = personService.create(person("guest"), familyId, churchId);

        assertThat(result.membershipInfo().statusCode()).isEqualTo("guest");
        assertThat(result.membershipInfo().statusLabel()).isEqualTo("Guest");

        var statuses = membershipStatusRepository.findByChurchIdOrderBySortOrderAsc(churchId);
        assertThat(statuses).hasSize(6);
        assertThat(statuses).extracting(MembershipStatus::getCode)
                .containsExactly("member", "regular_attender", "guest", "non_attender", "excluded", "disciplined");
    }

    @Test
    void existingChurchReusesStatusesWithoutDuplicates() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe");

        seeder.seed(churchId);
        assertThat(membershipStatusRepository.findByChurchIdOrderBySortOrderAsc(churchId)).hasSize(6);

        var first = personService.create(person("member"), familyId, churchId);
        var second = personService.create(person("guest"), familyId, churchId);

        assertThat(first.membershipInfo().statusLabel()).isEqualTo("Member");
        assertThat(second.membershipInfo().statusLabel()).isEqualTo("Guest");

        var statuses = membershipStatusRepository.findByChurchIdOrderBySortOrderAsc(churchId);
        assertThat(statuses).hasSize(6);
        assertThat(statuses).extracting(MembershipStatus::getCode).doesNotHaveDuplicates();
    }

    @Test
    void duplicateSeedingStaysIdempotent() {
        UUID churchId = UUID.randomUUID();

        assertThat(seeder.seed(churchId)).isEqualTo(6);
        assertThat(seeder.seed(churchId)).isZero();

        var statuses = membershipStatusRepository.findByChurchIdOrderBySortOrderAsc(churchId);
        assertThat(statuses).hasSize(6);
        assertThat(statuses).extracting(MembershipStatus::getCode).doesNotHaveDuplicates();
    }

    private UUID createFamily(UUID churchId, String name) {
        Family family = new Family();
        family.setChurchId(churchId);
        family.setName(name);
        return familyRepository.saveAndFlush(family).getId();
    }

    private CreatePersonDto person(String statusCode) {
        return new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                null,
                null,
                new PersonMembershipInfoDto(statusCode, null, null, null));
    }
}
