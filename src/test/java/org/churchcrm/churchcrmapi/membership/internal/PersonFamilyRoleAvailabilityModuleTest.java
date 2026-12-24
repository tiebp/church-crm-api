package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.membership.PostPersonDto;
import org.churchcrm.churchcrmapi.membership.PostPersonMembershipInfoDto;
import org.churchcrm.churchcrmapi.membership.PostPersonNameDto;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyRepository;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonService;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRole;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleRepository;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleSeeder;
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
class PersonFamilyRoleAvailabilityModuleTest {

    @MockitoBean
    private OrganizationFacade organizationFacade;

    @Autowired
    private PersonService personService;

    @Autowired
    private FamilyRoleSeeder familyRoleSeeder;

    @Autowired
    private FamilyRoleRepository familyRoleRepository;

    @Autowired
    private FamilyRepository familyRepository;

    @Test
    void newChurchGetsDefaultFamilyRolesBeforeRoleResolution() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe");

        var result = personService.create(person(familyId, "wife", "guest"), churchId);

        assertThat(result.familyRole()).isEqualTo("wife");
        assertThat(result.familyRoleLabel()).isEqualTo("Wife");

        var roles = familyRoleRepository.findByChurchIdOrderBySortOrderAsc(churchId);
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
        });
    }

    @Test
    void existingChurchReusesFamilyRolesWithoutDuplicates() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe");

        assertThat(familyRoleSeeder.seed(churchId)).isEqualTo(4);

        var first = personService.create(person(familyId, "wife", "member"), churchId);
        var second = personService.create(person(familyId, "wife", "guest"), churchId);

        assertThat(first.familyRoleLabel()).isEqualTo("Wife");
        assertThat(second.familyRoleLabel()).isEqualTo("Wife");

        var roles = familyRoleRepository.findByChurchIdOrderBySortOrderAsc(churchId);
        assertThat(roles).hasSize(4);
        assertThat(roles).extracting(FamilyRole::getCode).doesNotHaveDuplicates();
    }

    @Test
    void customActiveRoleResolvesAlongsideLazilySeededDefaults() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = createFamily(churchId, "Doe");
        FamilyRole guardian = new FamilyRole();
        guardian.setChurchId(churchId);
        guardian.setCode("guardian");
        guardian.setLabel("Guardian");
        guardian.setSortOrder(40);
        guardian.setActive(true);
        familyRoleRepository.saveAndFlush(guardian);

        var result = personService.create(person(familyId, "guardian", "guest"), churchId);

        assertThat(result.familyRole()).isEqualTo("guardian");
        assertThat(result.familyRoleLabel()).isEqualTo("Guardian");

        var roles = familyRoleRepository.findByChurchIdOrderBySortOrderAsc(churchId);
        assertThat(roles).hasSize(5);
        assertThat(roles).extracting(FamilyRole::getCode)
                .contains("husband", "wife", "child", "other", "guardian")
                .doesNotHaveDuplicates();
    }

    private UUID createFamily(UUID churchId, String name) {
        Family family = new Family();
        family.setChurchId(churchId);
        family.setCongregationId(UUID.randomUUID());
        family.setName(name);
        return familyRepository.saveAndFlush(family).getId();
    }

    private PostPersonDto person(UUID familyId, String familyRole, String statusCode) {
        return new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                familyRole,
                null,
                null,
                new PostPersonMembershipInfoDto(statusCode, null, null, null));
    }
}
