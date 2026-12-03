package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.membership.CreatePersonDto;
import org.churchcrm.churchcrmapi.membership.PersonContactInfoDto;
import org.churchcrm.churchcrmapi.membership.PersonMembershipInfoDto;
import org.churchcrm.churchcrmapi.membership.PersonNameDto;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class PersonMapperTest {

    private final PersonMapper mapper = new PersonMapperImpl();

    @Test
    void toDtoMapsEntityFieldsNestedValuesResolvedLabelsAndAudit() {
        var entity = new Person();
        entity.setId(UUID.randomUUID());
        entity.setChurchId(UUID.randomUUID());
        entity.setFamilyId(UUID.randomUUID());
        entity.setName(new PersonName("Jane", "Ann", "Doe"));
        entity.setFamilyRole("wife");
        entity.setDateOfBirth(LocalDate.of(1985, 4, 12));
        entity.setContactInfo(new PersonContactInfo(
                "+1 555 0100", "+1 555 0101", "+1 555 0102", "jane.doe@example.com",
                Map.of("facebook", "jane.doe", "instagram", "janedoe")));
        entity.setMembershipInfo(new PersonMembershipInfo(
                "member",
                LocalDate.of(2000, 1, 1),
                LocalDate.of(2010, 6, 20),
                LocalDate.of(2019, 1, 1)));

        var audit = new Audit();
        var createdAt = Instant.parse("2026-01-01T10:00:00Z");
        var updatedAt = Instant.parse("2026-01-02T10:00:00Z");
        audit.setCreatedAt(createdAt);
        audit.setCreatedBy("admin");
        audit.setUpdatedAt(updatedAt);
        audit.setUpdatedBy("admin");
        entity.setAudit(audit);

        var dto = mapper.toDto(entity, "Doe Family", "Member");

        assertThat(dto.id()).isEqualTo(entity.getId());
        assertThat(dto.churchId()).isEqualTo(entity.getChurchId());
        assertThat(dto.familyId()).isEqualTo(entity.getFamilyId());
        assertThat(dto.familyName()).isEqualTo("Doe Family");
        assertThat(dto.name()).isEqualTo(new PersonNameDto("Jane", "Ann", "Doe"));
        assertThat(dto.familyRole()).isEqualTo("wife");
        assertThat(dto.dateOfBirth()).isEqualTo(LocalDate.of(1985, 4, 12));
        assertThat(dto.contactInfo()).isEqualTo(new PersonContactInfoDto(
                "+1 555 0100", "+1 555 0101", "+1 555 0102", "jane.doe@example.com",
                Map.of("facebook", "jane.doe", "instagram", "janedoe")));
        assertThat(dto.membershipInfo().statusCode()).isEqualTo("member");
        assertThat(dto.membershipInfo().statusLabel()).isEqualTo("Member");
        assertThat(dto.membershipInfo().baptismDate()).isEqualTo(LocalDate.of(2000, 1, 1));
        assertThat(dto.membershipInfo().membershipDate()).isEqualTo(LocalDate.of(2010, 6, 20));
        assertThat(dto.membershipInfo().friendDate()).isEqualTo(LocalDate.of(2019, 1, 1));
        assertThat(dto.createdBy()).isEqualTo("admin");
        assertThat(dto.createdAt()).isEqualTo(createdAt);
        assertThat(dto.updatedBy()).isEqualTo("admin");
        assertThat(dto.updatedAt()).isEqualTo(updatedAt);
    }

    @Test
    void toDtoReturnsNullContactInfoWhenEntityContactInfoIsNull() {
        var entity = new Person();
        entity.setName(new PersonName(null, null, "Doe"));
        entity.setMembershipInfo(new PersonMembershipInfo("guest", null, null, null));

        var dto = mapper.toDto(entity, "Doe Family", "Guest");

        assertThat(dto.contactInfo()).isNull();
    }

    @Test
    void toDtoLeavesSocialNetworkEmptyWhenContactInfoHasNoNetworks() {
        var entity = new Person();
        entity.setName(new PersonName(null, null, "Doe"));
        entity.setContactInfo(new PersonContactInfo(
                null, null, null, "jane.doe@example.com", null));
        entity.setMembershipInfo(new PersonMembershipInfo("guest", null, null, null));

        var dto = mapper.toDto(entity, "Doe Family", "Guest");

        assertThat(dto.contactInfo()).isNotNull();
        assertThat(dto.contactInfo().socialNetwork()).isNull();
    }

    @Test
    void toEntityMapsCreateFieldsAndIgnoresServerControlledFields() {
        var dto = new CreatePersonDto(
                new PersonNameDto("Jane", "Ann", "Doe"),
                "wife",
                LocalDate.of(1985, 4, 12),
                new PersonContactInfoDto(
                        "+1 555 0100", "+1 555 0101", "+1 555 0102", "jane.doe@example.com",
                        Map.of("facebook", "jane.doe")),
                new PersonMembershipInfoDto(
                        "member",
                        LocalDate.of(2000, 1, 1),
                        LocalDate.of(2010, 6, 20),
                        LocalDate.of(2019, 1, 1)));

        var entity = mapper.toEntity(dto);

        assertThat(entity.getId()).isNull();
        assertThat(entity.getChurchId()).isNull();
        assertThat(entity.getFamilyId()).isNull();
        assertThat(entity.getName()).isEqualTo(new PersonName("Jane", "Ann", "Doe"));
        assertThat(entity.getFamilyRole()).isEqualTo("wife");
        assertThat(entity.getDateOfBirth()).isEqualTo(LocalDate.of(1985, 4, 12));
        assertThat(entity.getContactInfo()).isEqualTo(new PersonContactInfo(
                "+1 555 0100", "+1 555 0101", "+1 555 0102", "jane.doe@example.com",
                Map.of("facebook", "jane.doe")));
        assertThat(entity.getMembershipInfo()).isEqualTo(new PersonMembershipInfo(
                "member",
                LocalDate.of(2000, 1, 1),
                LocalDate.of(2010, 6, 20),
                LocalDate.of(2019, 1, 1)));
        assertThat(entity.getAudit()).isNotNull();
        assertThat(entity.getAudit().getCreatedAt()).isNull();
        assertThat(entity.getAudit().getCreatedBy()).isNull();
    }

    @Test
    void toEntityMapsNullContactInfoToNull() {
        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                null,
                null,
                new PersonMembershipInfoDto("guest", null, null, null));

        var entity = mapper.toEntity(dto);

        assertThat(entity.getContactInfo()).isNull();
    }
}
