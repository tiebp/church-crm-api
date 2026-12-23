package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.membership.CreateFamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRole;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleMapper;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleMapperImpl;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FamilyRoleMapperTest {

    private final FamilyRoleMapper mapper = new FamilyRoleMapperImpl();

    @Test
    void toDtoMapsEntityFieldsAndAudit() {
        var entity = new FamilyRole();
        entity.setId(UUID.randomUUID());
        entity.setChurchId(UUID.randomUUID());
        entity.setCode("guardian");
        entity.setLabel("Guardian");
        entity.setSortOrder(40);
        entity.setActive(true);

        var audit = new Audit();
        var createdAt = Instant.parse("2026-01-01T10:00:00Z");
        var updatedAt = Instant.parse("2026-01-02T10:00:00Z");
        audit.setCreatedAt(createdAt);
        audit.setCreatedBy("admin");
        audit.setUpdatedAt(updatedAt);
        audit.setUpdatedBy("admin");
        entity.setAudit(audit);

        var dto = mapper.toDto(entity);

        assertThat(dto.id()).isEqualTo(entity.getId());
        assertThat(dto.churchId()).isEqualTo(entity.getChurchId());
        assertThat(dto.code()).isEqualTo("guardian");
        assertThat(dto.label()).isEqualTo("Guardian");
        assertThat(dto.sortOrder()).isEqualTo(40);
        assertThat(dto.active()).isTrue();
        assertThat(dto.createdBy()).isEqualTo("admin");
        assertThat(dto.createdAt()).isEqualTo(createdAt);
        assertThat(dto.updatedBy()).isEqualTo("admin");
        assertThat(dto.updatedAt()).isEqualTo(updatedAt);
    }

    @Test
    void toEntityMapsCreateFieldsAndIgnoresServerControlledFields() {
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", 40);

        var entity = mapper.toEntity(dto);

        assertThat(entity.getId()).isNull();
        assertThat(entity.getChurchId()).isNull();
        assertThat(entity.getCode()).isEqualTo("guardian");
        assertThat(entity.getLabel()).isEqualTo("Guardian");
        assertThat(entity.getSortOrder()).isEqualTo(40);
        assertThat(entity.getActive()).isTrue();
        assertThat(entity.getAudit()).isNotNull();
        assertThat(entity.getAudit().getCreatedAt()).isNull();
        assertThat(entity.getAudit().getCreatedBy()).isNull();
    }
}
