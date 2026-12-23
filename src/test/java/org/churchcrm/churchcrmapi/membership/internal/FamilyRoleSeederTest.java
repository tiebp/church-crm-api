package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRole;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleRepository;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleSeeder;
import org.churchcrm.churchcrmapi.organization.ChurchCreated;
import org.churchcrm.churchcrmapi.organization.OrganizationFacade;
import org.churchcrm.churchcrmapi.utils.TestAuditingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.modulith.test.ApplicationModuleTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.modulith.test.Scenario;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

@ApplicationModuleTest
@Import(TestAuditingConfig.class)
class FamilyRoleSeederTest {

    @MockitoBean
    private OrganizationFacade organizationFacade;

    @Autowired
    private FamilyRoleSeeder seeder;

    @Autowired
    private FamilyRoleRepository repository;

    @Test
    void seedsFourDefaultsWhenChurchCreated(Scenario scenario) {
        UUID churchId = UUID.randomUUID();
        var event = churchCreated(churchId);

        scenario.publish(event)
                .andWaitForStateChange(() -> {
                    var roles = repository.findByChurchIdOrderBySortOrderAsc(churchId);
                    return roles.size() == 4 ? roles : null;
                })
                .andVerify(roles -> {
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
                        assertThat(role.getAudit().getUpdatedBy()).isEqualTo("system");
                        assertThat(role.getAudit().getCreatedAt()).isNotNull();
                        assertThat(role.getAudit().getUpdatedAt()).isNotNull();
                    });
                });
    }

    @Test
    @Transactional
    void duplicateDeliveryIsIdempotent() {
        UUID churchId = UUID.randomUUID();

        assertThat(seeder.seed(churchId)).isEqualTo(4);
        assertThat(repository.findByChurchIdOrderBySortOrderAsc(churchId)).hasSize(4);

        assertThatCode(() -> assertThat(seeder.seed(churchId)).isZero())
                .doesNotThrowAnyException();
        assertThat(repository.findByChurchIdOrderBySortOrderAsc(churchId)).hasSize(4);
    }

    private ChurchCreated churchCreated(UUID churchId) {
        return new ChurchCreated(churchId, "Test Church", "admin", "admin@test.com", "Admin User");
    }
}
