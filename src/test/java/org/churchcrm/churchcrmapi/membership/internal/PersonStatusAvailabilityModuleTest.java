package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.membership.PostPersonDto;
import org.churchcrm.churchcrmapi.membership.PostPersonMembershipInfoDto;
import org.churchcrm.churchcrmapi.membership.PostPersonNameDto;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyRepository;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonService;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatusRepository;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatusSeeder;
import org.churchcrm.churchcrmapi.organization.OrganizationFacade;
import org.churchcrm.churchcrmapi.utils.TestAuditingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ApplicationModuleTest
@Import(TestAuditingConfig.class)
@Transactional
class PersonStatusAvailabilityModuleTest {

    @MockitoBean
    private OrganizationFacade organizationFacade;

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

        var result = personService.create(person(familyId, "guest"), churchId);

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

        var first = personService.create(person(familyId, "member"), churchId);
        var second = personService.create(person(familyId, "guest"), churchId);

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
        family.setCongregationId(UUID.randomUUID());
        family.setName(name);
        return familyRepository.saveAndFlush(family).getId();
    }

    private PostPersonDto person(UUID familyId, String statusCode) {
        return new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                "other",
                null,
                null,
                new PostPersonMembershipInfoDto(statusCode, null, null, null));
    }
}
