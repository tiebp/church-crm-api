package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.membership.PersonContactInfoDto;
import org.churchcrm.churchcrmapi.membership.PersonNameDto;
import org.churchcrm.churchcrmapi.membership.PersonListMembershipInfoDto;
import org.churchcrm.churchcrmapi.membership.PostPersonContactInfoDto;
import org.churchcrm.churchcrmapi.membership.PostPersonDto;
import org.churchcrm.churchcrmapi.membership.PostPersonMembershipInfoDto;
import org.churchcrm.churchcrmapi.membership.PostPersonNameDto;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.people.*;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRole;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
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
        entity.setFamily(family("Doe Family"));
        entity.setMembershipStatus(status("member", "Member"));
        entity.setName(new PersonName("Jane", "Ann", "Doe"));
        entity.setFamilyRole("wife");
        entity.setFamilyRoleConfig(role("wife", "Wife"));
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

        var dto = mapper.toDto(entity);

        assertThat(dto.id()).isEqualTo(entity.getId());
        assertThat(dto.churchId()).isEqualTo(entity.getChurchId());
        assertThat(dto.familyId()).isEqualTo(entity.getFamilyId());
        assertThat(dto.familyName()).isEqualTo("Doe Family");
        assertThat(dto.name()).isEqualTo(new PersonNameDto("Jane", "Ann", "Doe"));
        assertThat(dto.familyRole()).isEqualTo("wife");
        assertThat(dto.familyRoleLabel()).isEqualTo("Wife");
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

        var dto = mapper.toDto(entity);

        assertThat(dto.contactInfo()).isNull();
    }

    @Test
    void toDtoLeavesSocialNetworkEmptyWhenContactInfoHasNoNetworks() {
        var entity = new Person();
        entity.setName(new PersonName(null, null, "Doe"));
        entity.setContactInfo(new PersonContactInfo(
                null, null, null, "jane.doe@example.com", null));
        entity.setMembershipInfo(new PersonMembershipInfo("guest", null, null, null));

        var dto = mapper.toDto(entity);

        assertThat(dto.contactInfo()).isNotNull();
        assertThat(dto.contactInfo().socialNetwork()).isNull();
    }

    @Test
    void toDtoLeavesMembershipInfoNullWhenEntityHasNone() {
        var entity = new Person();
        entity.setName(new PersonName(null, null, "Doe"));

        assertThat(mapper.toDto(entity).membershipInfo()).isNull();
    }

    @Test
    void toListItemMapsSummaryFieldsWithResolvedFamilyNameAndStatusLabel() {
        var entity = new Person();
        entity.setId(UUID.randomUUID());
        entity.setFamilyId(UUID.randomUUID());
        entity.setFamily(family("Doe Family"));
        entity.setMembershipStatus(status("member", "Member"));
        entity.setName(new PersonName("Jane", "Ann", "Doe"));
        entity.setFamilyRole("wife");
        entity.setFamilyRoleConfig(role("wife", "Wife"));
        entity.setDateOfBirth(LocalDate.of(1985, 4, 12));
        entity.setContactInfo(new PersonContactInfo(
                "+1 555 0100", null, null, "jane.doe@example.com", Map.of("facebook", "jane.doe")));
        entity.setMembershipInfo(new PersonMembershipInfo(
                "member",
                LocalDate.of(2000, 1, 1),
                LocalDate.of(2010, 6, 20),
                LocalDate.of(2019, 1, 1)));

        var dto = mapper.toListItem(entity);

        assertThat(dto.id()).isEqualTo(entity.getId());
        assertThat(dto.name()).isEqualTo(new PersonNameDto("Jane", "Ann", "Doe"));
        assertThat(dto.familyId()).isEqualTo(entity.getFamilyId());
        assertThat(dto.familyName()).isEqualTo("Doe Family");
        assertThat(dto.familyRole()).isEqualTo("wife");
        assertThat(dto.familyRoleLabel()).isEqualTo("Wife");
        assertThat(dto.dateOfBirth()).isEqualTo(LocalDate.of(1985, 4, 12));
        assertThat(dto.membershipInfo()).isEqualTo(
                new PersonListMembershipInfoDto("member", "Member"));
    }

    @Test
    void toListItemLeavesMembershipInfoNullWhenEntityHasNone() {
        var entity = new Person();
        entity.setName(new PersonName(null, null, "Doe"));

        var dto = mapper.toListItem(entity);

        assertThat(dto.familyName()).isNull();
        assertThat(dto.membershipInfo()).isNull();
    }

    @Test
    void toDtoListPreservesGivenOrder() {
        var family = family("Doe Family");
        var other = person(family, "other", "Bob", "Smith");
        var child = person(family, "child", "Zoe", "Zed");
        var childAmy = person(family, "child", "Amy", "Doe");
        var wife = person(family, "wife", "Jane", "Doe");
        var husband = person(family, "husband", "John", "Doe");

        var dtos = mapper.toDtoList(List.of(other, child, wife, husband, childAmy));

        assertThat(dtos).extracting(dto -> dto.name().firstName())
                .containsExactly("Bob", "Zoe", "Jane", "John", "Amy");
    }

    @Test
    void toEntityMapsCreateFieldsAndIgnoresServerControlledFields() {
        var familyId = UUID.randomUUID();
        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto("Jane", "Ann", "Doe"),
                "wife",
                LocalDate.of(1985, 4, 12),
                new PostPersonContactInfoDto(
                        "+1 555 0100", "+1 555 0101", "+1 555 0102", "jane.doe@example.com",
                        Map.of("facebook", "jane.doe")),
                new PostPersonMembershipInfoDto(
                        "member",
                        LocalDate.of(2000, 1, 1),
                        LocalDate.of(2010, 6, 20),
                        LocalDate.of(2019, 1, 1)));

        var entity = mapper.toEntity(dto);

        assertThat(entity.getId()).isNull();
        assertThat(entity.getChurchId()).isNull();
        assertThat(entity.getFamilyId()).isEqualTo(familyId);
        assertThat(entity.getName()).isEqualTo(new PersonName("Jane", "Ann", "Doe"));
        assertThat(entity.getFamilyRole()).isEqualTo("wife");
        assertThat(entity.getFamilyRoleConfig()).isNull();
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
        var dto = new PostPersonDto(
                UUID.randomUUID(),
                new PostPersonNameDto(null, null, "Doe"),
                "other",
                null,
                null,
                new PostPersonMembershipInfoDto("guest", null, null, null));

        var entity = mapper.toEntity(dto);

        assertThat(entity.getContactInfo()).isNull();
    }

    private Family family(String name) {
        Family family = new Family();
        family.setCongregationId(UUID.randomUUID());
        family.setName(name);
        return family;
    }

    private MembershipStatus status(String code, String label) {
        MembershipStatus status = new MembershipStatus();
        status.setCode(code);
        status.setLabel(label);
        return status;
    }

    private FamilyRole role(String code, String label) {
        var role = new FamilyRole();
        role.setCode(code);
        role.setLabel(label);
        role.setActive(true);
        return role;
    }

    private Person person(Family family, String role, String firstName, String lastName) {
        Person person = new Person();
        person.setId(UUID.randomUUID());
        person.setFamilyId(family.getId());
        person.setFamily(family);
        person.setName(new PersonName(firstName, null, lastName));
        person.setFamilyRole(role);
        person.setFamilyRoleConfig(role(role, switch (role) {
            case "husband" -> "Husband";
            case "wife" -> "Wife";
            case "child" -> "Child";
            default -> "Other";
        }));
        person.setMembershipInfo(new PersonMembershipInfo("member", null, null, null));
        return person;
    }
}
