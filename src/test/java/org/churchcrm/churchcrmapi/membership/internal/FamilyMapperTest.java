package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.membership.FamilyAddressDto;
import org.churchcrm.churchcrmapi.membership.PersonDto;
import org.churchcrm.churchcrmapi.membership.PostFamilyAddressDto;
import org.churchcrm.churchcrmapi.membership.PostFamilyDto;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyAddress;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyMapper;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyMapperImpl;
import org.churchcrm.churchcrmapi.membership.internal.people.Person;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonMapper;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonMapperImpl;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonMembershipInfo;
import org.churchcrm.churchcrmapi.membership.internal.people.PersonName;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class FamilyMapperTest {

    private final PersonMapper personMapper = new PersonMapperImpl();
    private final FamilyMapper mapper = new FamilyMapperImpl(personMapper);

    @Test
    void toDtoMapsEntityFieldsNestedAddressAndAudit() {
        var entity = new Family();
        entity.setId(UUID.randomUUID());
        entity.setChurchId(UUID.randomUUID());
        UUID congregationId = UUID.randomUUID();
        entity.setCongregationId(congregationId);
        entity.setName("Doe");
        entity.setAddress(new FamilyAddress("123 Main Street", "Suite 100", "Springfield", "Illinois", "United States", "62701"));
        entity.setWeddingDate(LocalDate.of(2005, 6, 18));

        var audit = new Audit();
        var createdAt = Instant.parse("2026-01-01T10:00:00Z");
        var updatedAt = Instant.parse("2026-01-02T10:00:00Z");
        audit.setCreatedAt(createdAt);
        audit.setCreatedBy("admin");
        audit.setUpdatedAt(updatedAt);
        audit.setUpdatedBy("admin");
        entity.setAudit(audit);

        var dto = mapper.toDto(entity, List.of());

        assertThat(dto.id()).isEqualTo(entity.getId());
        assertThat(dto.churchId()).isEqualTo(entity.getChurchId());
        assertThat(dto.congregationId()).isEqualTo(congregationId);
        assertThat(dto.name()).isEqualTo("Doe");
        assertThat(dto.address()).isEqualTo(new FamilyAddressDto(
                "123 Main Street", "Suite 100", "Springfield", "Illinois", "United States", "62701"));
        assertThat(dto.weddingDate()).isEqualTo(LocalDate.of(2005, 6, 18));
        assertThat(dto.people()).isEmpty();
        assertThat(dto.createdBy()).isEqualTo("admin");
        assertThat(dto.createdAt()).isEqualTo(createdAt);
        assertThat(dto.updatedBy()).isEqualTo("admin");
        assertThat(dto.updatedAt()).isEqualTo(updatedAt);
    }

    @Test
    void toDtoMapsOrderedRosterInGivenOrder() {
        var entity = new Family();
        entity.setId(UUID.randomUUID());
        entity.setName("Doe");

        var wife = person(entity, "wife", "Jane", "Doe");
        var husband = person(entity, "husband", "John", "Doe");
        var child = person(entity, "child", "Amy", "Doe");

        var dto = mapper.toDto(entity, List.of(wife, child, husband));

        assertThat(dto.people()).extracting(PersonDto::id)
                .containsExactly(wife.getId(), child.getId(), husband.getId());
        assertThat(dto.people()).extracting(PersonDto::familyName)
                .containsOnly("Doe");
        assertThat(dto.people()).extracting(person -> person.membershipInfo().statusLabel())
                .containsOnly("Member");
    }

    @Test
    void toDtoMapsEmptyRoster() {
        var entity = new Family();
        entity.setId(UUID.randomUUID());
        entity.setName("Doe");

        var dto = mapper.toDto(entity, List.of());

        assertThat(dto.people()).isEmpty();
    }

    @Test
    void toDtoReturnsNullAddressWhenEntityAddressIsNull() {
        var entity = new Family();
        entity.setName("Doe");

        var dto = mapper.toDto(entity, List.of());

        assertThat(dto.address()).isNull();
    }

    @Test
    void toDtoReturnsNullAddressWhenAllAddressFieldsAreNull() {
        var entity = new Family();
        entity.setName("Doe");
        entity.setAddress(new FamilyAddress());

        var dto = mapper.toDto(entity, List.of());

        assertThat(dto.address()).isNull();
    }

    @Test
    void toSummaryMapsOnlyListFields() {
        var entity = new Family();
        entity.setId(UUID.randomUUID());
        entity.setChurchId(UUID.randomUUID());
        UUID congregationId = UUID.randomUUID();
        entity.setCongregationId(congregationId);
        entity.setName("Doe");
        entity.setAddress(new FamilyAddress("123 Main Street", null, "Springfield", null, null, null));
        entity.setWeddingDate(LocalDate.of(2005, 6, 18));

        var dto = mapper.toSummary(entity);

        assertThat(dto.id()).isEqualTo(entity.getId());
        assertThat(dto.churchId()).isEqualTo(entity.getChurchId());
        assertThat(dto.congregationId()).isEqualTo(congregationId);
        assertThat(dto.name()).isEqualTo("Doe");
        assertThat(dto.address()).isEqualTo(new FamilyAddressDto(
                "123 Main Street", null, "Springfield", null, null, null));
        assertThat(dto.weddingDate()).isEqualTo(LocalDate.of(2005, 6, 18));
    }

    @Test
    void toSummaryLeavesEmptyAddressNull() {
        var entity = new Family();
        entity.setName("Doe");
        entity.setAddress(new FamilyAddress());

        assertThat(mapper.toSummary(entity).address()).isNull();
    }

    @Test
    void toEntityMapsCreateFieldsAndIgnoresServerControlledFields() {
        var address = new PostFamilyAddressDto("123 Main Street", null, "Springfield", null, null, null);
        UUID congregationId = UUID.randomUUID();
        var dto = new PostFamilyDto("Doe", address, LocalDate.of(2005, 6, 18), congregationId);

        var entity = mapper.toEntity(dto);

        assertThat(entity.getId()).isNull();
        assertThat(entity.getChurchId()).isNull();
        assertThat(entity.getCongregationId()).isNull();
        assertThat(entity.getName()).isEqualTo("Doe");
        assertThat(entity.getAddress()).isEqualTo(new FamilyAddress("123 Main Street", null, "Springfield", null, null, null));
        assertThat(entity.getWeddingDate()).isEqualTo(LocalDate.of(2005, 6, 18));
        assertThat(entity.getAudit()).isNotNull();
        assertThat(entity.getAudit().getCreatedAt()).isNull();
        assertThat(entity.getAudit().getCreatedBy()).isNull();
    }

    @Test
    void toEntityMapsNullAddressToNull() {
        var dto = new PostFamilyDto("Doe", null, null, null);

        var entity = mapper.toEntity(dto);

        assertThat(entity.getAddress()).isNull();
    }

    private Person person(Family family, String familyRole, String firstName, String lastName) {
        var status = new MembershipStatus();
        status.setCode("member");
        status.setLabel("Member");

        var person = new Person();
        person.setId(UUID.randomUUID());
        person.setChurchId(family.getChurchId());
        person.setFamilyId(family.getId());
        person.setFamily(family);
        person.setName(new PersonName(firstName, null, lastName));
        person.setFamilyRole(familyRole);
        person.setMembershipInfo(new PersonMembershipInfo("member", null, null, null));
        person.setMembershipStatus(status);
        return person;
    }
}
