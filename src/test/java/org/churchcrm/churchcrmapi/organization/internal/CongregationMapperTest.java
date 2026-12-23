package org.churchcrm.churchcrmapi.organization.internal;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.organization.AddressDto;
import org.churchcrm.churchcrmapi.organization.CongregationDto;
import org.churchcrm.churchcrmapi.organization.CongregationSummaryDto;
import org.churchcrm.churchcrmapi.organization.PostCongregationDto;
import org.churchcrm.churchcrmapi.organization.internal.church.Church;
import org.churchcrm.churchcrmapi.organization.internal.congregation.Address;
import org.churchcrm.churchcrmapi.organization.internal.congregation.Congregation;
import org.churchcrm.churchcrmapi.organization.internal.congregation.CongregationMapper;
import org.churchcrm.churchcrmapi.organization.internal.congregation.CongregationMapperImpl;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class CongregationMapperTest {

    private final CongregationMapper mapper = new CongregationMapperImpl();

    @Test
    void toDtoMapsChurchIdAddressAndFlattenedAudit() {
        var churchId = UUID.randomUUID();
        var church = new Church();
        church.setId(churchId);

        var entity = new Congregation();
        entity.setId(UUID.randomUUID());
        entity.setName("North Campus");
        entity.setIsMain(false);
        entity.setAddress(new Address("123 Main Street", "Suite 100", "Springfield", "62701"));
        entity.setChurch(church);
        var audit = new Audit();
        var createdAt = Instant.parse("2026-01-01T10:00:00Z");
        var updatedAt = Instant.parse("2026-01-02T10:00:00Z");
        audit.setCreatedBy("admin");
        audit.setCreatedAt(createdAt);
        audit.setUpdatedBy("editor");
        audit.setUpdatedAt(updatedAt);
        entity.setAudit(audit);

        CongregationDto dto = mapper.toDto(entity);

        assertThat(dto.id()).isEqualTo(entity.getId());
        assertThat(dto.churchId()).isEqualTo(churchId);
        assertThat(dto.name()).isEqualTo("North Campus");
        assertThat(dto.isMain()).isFalse();
        assertThat(dto.address()).isEqualTo(new AddressDto("123 Main Street", "Suite 100", "Springfield", "62701"));
        assertThat(dto.createdBy()).isEqualTo("admin");
        assertThat(dto.createdAt()).isEqualTo(createdAt);
        assertThat(dto.updatedBy()).isEqualTo("editor");
        assertThat(dto.updatedAt()).isEqualTo(updatedAt);
    }

    @Test
    void toSummaryMapsListFieldsWithoutAudit() {
        var churchId = UUID.randomUUID();
        var church = new Church();
        church.setId(churchId);
        var entity = new Congregation();
        entity.setId(UUID.randomUUID());
        entity.setName("Main");
        entity.setIsMain(true);
        entity.setAddress(new Address("123 Main Street", null, "Springfield", null));
        entity.setChurch(church);

        CongregationSummaryDto dto = mapper.toSummary(entity);

        assertThat(dto.id()).isEqualTo(entity.getId());
        assertThat(dto.churchId()).isEqualTo(churchId);
        assertThat(dto.name()).isEqualTo("Main");
        assertThat(dto.isMain()).isTrue();
        assertThat(dto.address()).isEqualTo(new AddressDto("123 Main Street", null, "Springfield", null));
    }

    @Test
    void toEntityMapsNameAndAddressAndIgnoresServerControlledFields() {
        var dto = new PostCongregationDto("North Campus",
                new AddressDto("123 Main Street", null, "Springfield", "62701"));

        Congregation entity = mapper.toEntity(dto);

        assertThat(entity.getId()).isNull();
        assertThat(entity.getName()).isEqualTo("North Campus");
        assertThat(entity.getIsMain()).isFalse();
        assertThat(entity.getChurch()).isNull();
        assertThat(entity.getAddress().getLine1()).isEqualTo("123 Main Street");
        assertThat(entity.getAddress().getLine2()).isNull();
        assertThat(entity.getAddress().getCity()).isEqualTo("Springfield");
        assertThat(entity.getAddress().getPostalCode()).isEqualTo("62701");
        assertThat(entity.getAudit()).isNotNull();
        assertThat(entity.getAudit().getCreatedAt()).isNull();
        assertThat(entity.getAudit().getCreatedBy()).isNull();
    }

    @Test
    void toEntityMapsNullAddressToNull() {
        Congregation entity = mapper.toEntity(new PostCongregationDto("North Campus", null));

        assertThat(entity.getAddress()).isNull();
    }
}
