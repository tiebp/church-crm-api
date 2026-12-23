package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;
import org.churchcrm.churchcrmapi.crosscutting.web.InvalidSortException;
import org.churchcrm.churchcrmapi.membership.*;
import org.churchcrm.churchcrmapi.membership.internal.families.*;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyConflictException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyCongregationNotFoundException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyMainCongregationNotFoundException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyNameAlreadyExistsException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyNotFoundException;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilyNameConflictResolver;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilyRosterSort;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilySortResolver;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.PatchFamilyNameConflictResolver;
import org.churchcrm.churchcrmapi.membership.internal.people.*;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
import org.churchcrm.churchcrmapi.organization.OrganizationFacade;
import org.churchcrm.churchcrmapi.organization.CongregationDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FamilyServiceTest {

    @Mock
    private FamilyRepository repository;

    @Spy
    private PersonMapper personMapper = new PersonMapperImpl();

    @Spy
    private FamilyMapper mapper = new FamilyMapperImpl(personMapper);

    @Spy
    private FamilySortResolver familySortResolver = new FamilySortResolver();

    @Mock
    private OrganizationFacade organizationFacade;

    private FamilyService service;

    @BeforeEach
    void setUp() {
        service = new FamilyService(
                repository,
                mapper,
                familySortResolver,
                organizationFacade,
                List.of(new FamilyNameConflictResolver()),
                List.of(new PatchFamilyNameConflictResolver()));
    }

    @Test
    void createScopesFamilyToChurchAndReturnsCreatedDto() {
        UUID churchId = UUID.randomUUID();
        var dto = new PostFamilyDto(
                "  Doe  ",
                new PostFamilyAddressDto("123 Main Street", "Suite 100", "Springfield", "Illinois", "United States", "62701"),
                LocalDate.of(2005, 6, 18),
                null);
        UUID congregationId = UUID.randomUUID();
        when(organizationFacade.findMainByChurchId(churchId))
                .thenReturn(Optional.of(congregation(churchId, congregationId)));
        when(repository.saveAndFlush(any(Family.class))).thenAnswer(invocation -> {
            Family saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            var audit = new Audit();
            audit.setCreatedBy("user");
            audit.setCreatedAt(Instant.parse("2026-01-01T10:00:00Z"));
            audit.setUpdatedBy("user");
            audit.setUpdatedAt(Instant.parse("2026-01-01T10:00:00Z"));
            saved.setAudit(audit);
            return saved;
        });

        var result = service.create(dto, churchId);

        assertThat(result.churchId()).isEqualTo(churchId);
        assertThat(result.congregationId()).isEqualTo(congregationId);
        assertThat(result.name()).isEqualTo("Doe");
        assertThat(result.address()).isEqualTo(new FamilyAddressDto(
                "123 Main Street", "Suite 100", "Springfield", "Illinois", "United States", "62701"));
        assertThat(result.weddingDate()).isEqualTo(LocalDate.of(2005, 6, 18));
        assertThat(result.people()).isEmpty();
        assertThat(result.createdBy()).isEqualTo("user");
        assertThat(result.createdAt()).isEqualTo(Instant.parse("2026-01-01T10:00:00Z"));
        assertThat(result.updatedBy()).isEqualTo("user");
        assertThat(result.updatedAt()).isEqualTo(Instant.parse("2026-01-01T10:00:00Z"));
    }

    @Test
    void createRejectsDuplicateNameInSameChurch() {
        UUID churchId = UUID.randomUUID();
        var dto = new PostFamilyDto("Doe", null, null, null);
        when(repository.existsByChurchIdAndNameIgnoreCase(churchId, "Doe")).thenReturn(true);

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(FamilyNameAlreadyExistsException.class)
                .extracting(ex -> ((ConflictException) ex).getConflictType())
                .isEqualTo("name");

        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(organizationFacade);
    }

    @Test
    void createMapsUniqueIndexRaceToConflict() {
        UUID churchId = UUID.randomUUID();
        var dto = new PostFamilyDto("Doe", null, null, null);
        when(organizationFacade.findMainByChurchId(churchId))
                .thenReturn(Optional.of(congregation(churchId, UUID.randomUUID())));
        when(repository.saveAndFlush(any(Family.class)))
                .thenThrow(constraintViolation(FamilyNameConflictResolver.UNIQUE_NAME_INDEX));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(FamilyNameAlreadyExistsException.class)
                .extracting(ex -> ((ConflictException) ex).getConflictType())
                .isEqualTo("name");
    }

    @Test
    void createMapsUnknownConstraintRaceToGenericConflict() {
        UUID churchId = UUID.randomUUID();
        var dto = new PostFamilyDto("Doe", null, null, null);
        when(organizationFacade.findMainByChurchId(churchId))
                .thenReturn(Optional.of(congregation(churchId, UUID.randomUUID())));
        when(repository.saveAndFlush(any(Family.class)))
                .thenThrow(constraintViolation("idx_other"));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(FamilyConflictException.class)
                .hasMessage("Family conflicts with an existing record")
                .satisfies(ex -> {
                    ConflictException conflict = (ConflictException) ex;
                    assertThat(conflict.getConflictType()).isNull();
                    assertThat(conflict.getConflictValue()).isNull();
                });
    }

    @Test
    void createLeavesAuditFieldsToTheListener() {
        UUID churchId = UUID.randomUUID();
        var dto = new PostFamilyDto("Doe", null, null, null);
        when(organizationFacade.findMainByChurchId(churchId))
                .thenReturn(Optional.of(congregation(churchId, UUID.randomUUID())));
        AtomicReference<Family> persisted = new AtomicReference<>();
        when(repository.saveAndFlush(any(Family.class))).thenAnswer(invocation -> {
            Family saved = invocation.getArgument(0);
            persisted.set(saved);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        service.create(dto, churchId);

        Audit audit = persisted.get().getAudit();
        assertThat(audit).isNotNull();
        assertThat(audit.getCreatedBy()).isNull();
        assertThat(audit.getCreatedAt()).isNull();
        assertThat(audit.getUpdatedBy()).isNull();
        assertThat(audit.getUpdatedAt()).isNull();
    }

    @Test
    void createUsesOnlyFamilyRepositoryAndCongregationDirectory() {
        UUID churchId = UUID.randomUUID();
        var dto = new PostFamilyDto("Doe", null, null, null);
        when(organizationFacade.findMainByChurchId(churchId))
                .thenReturn(Optional.of(congregation(churchId, UUID.randomUUID())));
        when(repository.saveAndFlush(any(Family.class))).thenAnswer(invocation -> {
            Family saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        service.create(dto, churchId);

        verify(repository).existsByChurchIdAndNameIgnoreCase(churchId, "Doe");
        verify(repository).saveAndFlush(any(Family.class));
        verifyNoMoreInteractions(repository);
        verify(organizationFacade).findMainByChurchId(churchId);
    }

    @Test
    void createWithProvidedCongregationAssignsItWithoutMainLookup() {
        UUID churchId = UUID.randomUUID();
        UUID congregationId = UUID.randomUUID();
        var dto = new PostFamilyDto("Doe", null, null, congregationId);
        when(organizationFacade.findByIdAndChurchId(congregationId, churchId))
                .thenReturn(Optional.of(congregation(churchId, congregationId)));
        when(repository.saveAndFlush(any(Family.class))).thenAnswer(invocation -> {
            Family saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        var result = service.create(dto, churchId);

        assertThat(result.congregationId()).isEqualTo(congregationId);
        verify(organizationFacade).findByIdAndChurchId(congregationId, churchId);
        verify(organizationFacade, never()).findMainByChurchId(any());
    }

    @Test
    void createRejectsUnknownCongregationWithoutSaving() {
        UUID churchId = UUID.randomUUID();
        UUID congregationId = UUID.randomUUID();
        var dto = new PostFamilyDto("Doe", null, null, congregationId);
        when(organizationFacade.findByIdAndChurchId(congregationId, churchId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(FamilyCongregationNotFoundException.class);

        verify(repository, never()).saveAndFlush(any());
        verify(organizationFacade, never()).findMainByChurchId(any());
    }

    @Test
    void createRejectsMissingMainCongregationWithoutSaving() {
        UUID churchId = UUID.randomUUID();
        var dto = new PostFamilyDto("Doe", null, null, null);
        when(organizationFacade.findMainByChurchId(churchId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(FamilyMainCongregationNotFoundException.class);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateNameChangesNamePreservesCongregationRosterAndAudit() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID congregationId = UUID.randomUUID();
        Family family = family(churchId, familyId, "Doe");
        family.setCongregationId(congregationId);
        var audit = new Audit();
        audit.setCreatedBy("creator");
        audit.setCreatedAt(Instant.parse("2026-01-01T10:00:00Z"));
        audit.setUpdatedBy("creator");
        audit.setUpdatedAt(Instant.parse("2026-01-01T10:00:00Z"));
        family.setAudit(audit);
        UUID personId = UUID.randomUUID();
        Person rosterMember = person(churchId, familyId, personId, "husband", "John", "Doe", "member");
        family.setPeople(List.of(rosterMember));
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.of(family));
        when(repository.existsByChurchIdAndNameIgnoreCaseAndIdNot(churchId, "New Name", familyId)).thenReturn(false);
        when(repository.saveAndFlush(any(Family.class))).thenAnswer(invocation -> {
            Family saved = invocation.getArgument(0);
            saved.getAudit().setUpdatedBy("editor");
            saved.getAudit().setUpdatedAt(Instant.parse("2026-01-02T10:00:00Z"));
            return saved;
        });

        var result = service.update(familyId, new PatchFamilyDto("  New Name  ", null), churchId);

        assertThat(result.name()).isEqualTo("New Name");
        assertThat(result.congregationId()).isEqualTo(congregationId);
        assertThat(result.people()).extracting(PersonDto::id).containsExactly(personId);
        assertThat(result.createdBy()).isEqualTo("creator");
        assertThat(result.createdAt()).isEqualTo(Instant.parse("2026-01-01T10:00:00Z"));
        assertThat(result.updatedBy()).isEqualTo("editor");
        assertThat(result.updatedAt()).isEqualTo(Instant.parse("2026-01-02T10:00:00Z"));
        verify(repository).saveAndFlush(any(Family.class));
        verifyNoInteractions(organizationFacade);
    }

    @Test
    void updateCongregationChangesCongregationAndKeepsName() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID oldCongregationId = UUID.randomUUID();
        UUID newCongregationId = UUID.randomUUID();
        Family family = family(churchId, familyId, "Doe");
        family.setCongregationId(oldCongregationId);
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.of(family));
        when(organizationFacade.findByIdAndChurchId(newCongregationId, churchId))
                .thenReturn(Optional.of(congregation(churchId, newCongregationId)));
        when(repository.saveAndFlush(any(Family.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.update(familyId, new PatchFamilyDto("Doe", newCongregationId), churchId);

        assertThat(result.name()).isEqualTo("Doe");
        assertThat(result.congregationId()).isEqualTo(newCongregationId);
        verify(repository, never()).existsByChurchIdAndNameIgnoreCaseAndIdNot(any(), any(), any());
        verify(repository).saveAndFlush(any(Family.class));
    }

    @Test
    void updateBothFieldsAppliesBoth() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID oldCongregationId = UUID.randomUUID();
        UUID newCongregationId = UUID.randomUUID();
        Family family = family(churchId, familyId, "Doe");
        family.setCongregationId(oldCongregationId);
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.of(family));
        when(repository.existsByChurchIdAndNameIgnoreCaseAndIdNot(churchId, "Smith", familyId)).thenReturn(false);
        when(organizationFacade.findByIdAndChurchId(newCongregationId, churchId))
                .thenReturn(Optional.of(congregation(churchId, newCongregationId)));
        when(repository.saveAndFlush(any(Family.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.update(
                familyId, new PatchFamilyDto("Smith", newCongregationId), churchId);

        assertThat(result.name()).isEqualTo("Smith");
        assertThat(result.congregationId()).isEqualTo(newCongregationId);
        verify(repository).saveAndFlush(any(Family.class));
    }

    @Test
    void updateIdenticalValuesReturnsUnchangedWithoutSaving() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID congregationId = UUID.randomUUID();
        Family family = family(churchId, familyId, "Doe");
        family.setCongregationId(congregationId);
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.of(family));

        var result = service.update(familyId, new PatchFamilyDto("Doe", congregationId), churchId);

        assertThat(result.name()).isEqualTo("Doe");
        assertThat(result.congregationId()).isEqualTo(congregationId);
        verifyNoInteractions(organizationFacade);
        verify(repository, never()).existsByChurchIdAndNameIgnoreCaseAndIdNot(any(), any(), any());
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateAllowsCaseOnlyOwnNameChange() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        Family family = family(churchId, familyId, "Doe");
        family.setCongregationId(UUID.randomUUID());
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.of(family));
        when(repository.existsByChurchIdAndNameIgnoreCaseAndIdNot(churchId, "DOE", familyId)).thenReturn(false);
        when(repository.saveAndFlush(any(Family.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.update(familyId, new PatchFamilyDto("DOE", null), churchId);

        assertThat(result.name()).isEqualTo("DOE");
        verify(repository).saveAndFlush(any(Family.class));
    }

    @Test
    void updateRejectsDuplicateNameWithoutSaving() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        Family family = family(churchId, familyId, "Doe");
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.of(family));
        when(repository.existsByChurchIdAndNameIgnoreCaseAndIdNot(churchId, "Smith", familyId)).thenReturn(true);

        assertThatThrownBy(() -> service.update(familyId, new PatchFamilyDto("Smith", null), churchId))
                .isInstanceOf(FamilyNameAlreadyExistsException.class)
                .extracting(ex -> ((ConflictException) ex).getConflictType())
                .isEqualTo("name");

        verifyNoInteractions(organizationFacade);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateRejectsUnknownCongregationWithoutSaving() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID unknownCongregationId = UUID.randomUUID();
        Family family = family(churchId, familyId, "Doe");
        family.setCongregationId(UUID.randomUUID());
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.of(family));
        when(organizationFacade.findByIdAndChurchId(unknownCongregationId, churchId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(
                familyId, new PatchFamilyDto("Doe", unknownCongregationId), churchId))
                .isInstanceOf(FamilyCongregationNotFoundException.class);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateRejectsMissingFamily() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.update(familyId, new PatchFamilyDto("Smith", null), churchId))
                .isInstanceOf(FamilyNotFoundException.class);

        verifyNoInteractions(organizationFacade);
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void updateMapsUniqueNameRaceToConflict() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        Family family = family(churchId, familyId, "Doe");
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.of(family));
        when(repository.existsByChurchIdAndNameIgnoreCaseAndIdNot(churchId, "Smith", familyId)).thenReturn(false);
        when(repository.saveAndFlush(any(Family.class)))
                .thenThrow(constraintViolation(FamilyNameConflictResolver.UNIQUE_NAME_INDEX));

        assertThatThrownBy(() -> service.update(familyId, new PatchFamilyDto("Smith", null), churchId))
                .isInstanceOf(FamilyNameAlreadyExistsException.class)
                .extracting(ex -> ((ConflictException) ex).getConflictType())
                .isEqualTo("name");
    }

    @Test
    void updateMapsUnknownConstraintRaceToGenericConflict() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        Family family = family(churchId, familyId, "Doe");
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.of(family));
        when(repository.existsByChurchIdAndNameIgnoreCaseAndIdNot(churchId, "Smith", familyId)).thenReturn(false);
        when(repository.saveAndFlush(any(Family.class)))
                .thenThrow(constraintViolation("idx_other"));

        assertThatThrownBy(() -> service.update(familyId, new PatchFamilyDto("Smith", null), churchId))
                .isInstanceOf(FamilyConflictException.class);
    }

    @Test
    void getByIdLoadsFamilyAndRosterInChurchScope() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        Family family = family(churchId, familyId, "Doe Family");
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER))
                .thenReturn(Optional.of(family));

        UUID husbandId = UUID.randomUUID();
        UUID wifeId = UUID.randomUUID();
        UUID childAmyId = UUID.randomUUID();
        UUID childZoeId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();

        Person other = person(churchId, familyId, otherId, "other", "Bob", "Smith", "retired");
        Person childZoe = person(churchId, familyId, childZoeId, "child", "Zoe", "Zed", "member");
        Person wife = person(churchId, familyId, wifeId, "wife", "Jane", "Doe", "guest");
        Person husband = person(churchId, familyId, husbandId, "husband", "John", "Doe", "member");
        Person childAmy = person(churchId, familyId, childAmyId, "child", "Amy", "Doe", "member");
        other.setFamily(family);
        childZoe.setFamily(family);
        wife.setFamily(family);
        husband.setFamily(family);
        childAmy.setFamily(family);

        childZoe.setMembershipStatus(status("member", "Member"));
        wife.setMembershipStatus(status("guest", "Guest"));
        husband.setMembershipStatus(status("member", "Member"));
        childAmy.setMembershipStatus(status("member", "Member"));
        List<Person> roster = List.of(other, childZoe, wife, husband, childAmy);
        family.setPeople(roster);

        var result = service.getById(familyId, churchId);

        assertThat(result.id()).isEqualTo(familyId);
        assertThat(result.people()).extracting(PersonDto::id)
                .containsExactly(otherId, childZoeId, wifeId, husbandId, childAmyId);
        assertThat(result.people()).extracting(PersonDto::familyName)
                .containsOnly("Doe Family");
        assertThat(result.people()).extracting(person -> person.membershipInfo().statusLabel())
                .containsExactly(null, "Member", "Guest", "Member", "Member");
        verify(repository).findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void getByIdReturnsEmptyRosterForFamilyWithoutPeople() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER))
                .thenReturn(Optional.of(family(churchId, familyId, "Doe Family")));

        var result = service.getById(familyId, churchId);

        assertThat(result.people()).isEmpty();
    }

    @Test
    void getByIdReturnsNotFoundForMissingFamily() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchId, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(familyId, churchId))
                .isInstanceOf(FamilyNotFoundException.class);
    }

    @Test
    void getByIdReturnsNotFoundForFamilyInAnotherChurch() {
        UUID churchX = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchX, familyId, FamilyRosterSort.FAMILY_ORDER)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(familyId, churchX))
                .isInstanceOf(FamilyNotFoundException.class);
    }

    @Test
    void searchUsesDefaultPagingAndMapsSummaries() {
        UUID churchId = UUID.randomUUID();
        Family family = family(churchId, UUID.randomUUID(), "Doe Family");
        family.setAddress(new FamilyAddress("123 Main Street", null, "Springfield", null, null, null));
        family.setWeddingDate(LocalDate.of(2005, 6, 18));
        Page<Family> page = new PageImpl<>(
                List.of(family),
                PageRequest.of(0, 20),
                1);
        when(repository.findAll(
                ArgumentMatchers.<Specification<Family>>any(),
                any(Pageable.class))).thenReturn(page);

        var result = service.search(
                new FamilySearchFilter("  "),
                PageRequest.of(0, 20),
                churchId);

        assertThat(result.content()).hasSize(1);
        assertThat(result.content().getFirst().id()).isEqualTo(family.getId());
        assertThat(result.content().getFirst().churchId()).isEqualTo(churchId);
        assertThat(result.content().getFirst().name()).isEqualTo("Doe Family");
        assertThat(result.content().getFirst().address().line1()).isEqualTo("123 Main Street");
        assertThat(result.content().getFirst().weddingDate()).isEqualTo(LocalDate.of(2005, 6, 18));
        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(20);
        assertThat(result.totalElements()).isEqualTo(1);
        assertThat(result.totalPages()).isEqualTo(1);
        assertThat(result.first()).isTrue();
        assertThat(result.last()).isTrue();

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(ArgumentMatchers.<Specification<Family>>any(), captor.capture());
        assertThat(captor.getValue().getSort()).isEqualTo(
                Sort.by(Sort.Order.asc("audit.updatedAt")));
    }

    @Test
    void searchReturnsEmptyPage() {
        UUID churchId = UUID.randomUUID();
        when(repository.findAll(
                ArgumentMatchers.<Specification<Family>>any(),
                any(Pageable.class))).thenReturn(Page.empty(PageRequest.of(0, 20)));

        var result = service.search(
                new FamilySearchFilter("missing"),
                PageRequest.of(0, 20, Sort.by("name").ascending()),
                churchId);

        assertThat(result.content()).isEmpty();
        assertThat(result.totalElements()).isZero();
        assertThat(result.first()).isTrue();
        assertThat(result.last()).isTrue();
    }

    @Test
    void searchMapsNameDescendingSortToEntityPath() {
        UUID churchId = UUID.randomUUID();
        when(repository.findAll(
                ArgumentMatchers.<Specification<Family>>any(),
                any(Pageable.class))).thenReturn(Page.empty(PageRequest.of(0, 20)));

        service.search(
                new FamilySearchFilter(null),
                PageRequest.of(0, 20, Sort.by("name").descending()),
                churchId);

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(ArgumentMatchers.<Specification<Family>>any(), captor.capture());
        assertThat(captor.getValue().getSort()).isEqualTo(
                Sort.by(Sort.Order.desc("name"), Sort.Order.asc("audit.updatedAt")));
    }

    @Test
    void searchRejectsInvalidSortBeforeQuerying() {
        UUID churchId = UUID.randomUUID();

        assertThatThrownBy(() -> service.search(
                new FamilySearchFilter(null),
                PageRequest.of(0, 20, Sort.by("churchId")),
                churchId))
                .isInstanceOf(InvalidSortException.class)
                .satisfies(ex -> assertThat(((InvalidSortException) ex).getAllowedFields())
                        .contains("name"));

        verifyNoInteractions(repository);
    }

    private Family family(UUID churchId, UUID familyId, String name) {
        Family family = new Family();
        family.setId(familyId);
        family.setChurchId(churchId);
        family.setName(name);
        return family;
    }

    private CongregationDto congregation(UUID churchId, UUID congregationId) {
        return new CongregationDto(
                congregationId,
                churchId,
                "Main Congregation",
                true,
                null,
                null,
                null,
                null,
                null);
    }

    private Person person(
            UUID churchId,
            UUID familyId,
            UUID personId,
            String familyRole,
            String firstName,
            String lastName,
            String statusCode) {
        Person person = new Person();
        person.setId(personId);
        person.setChurchId(churchId);
        person.setFamilyId(familyId);
        person.setName(new PersonName(firstName, null, lastName));
        person.setFamilyRole(familyRole);
        person.setMembershipInfo(new PersonMembershipInfo(statusCode, null, null, null));
        return person;
    }

    private MembershipStatus status(String code, String label) {
        MembershipStatus status = new MembershipStatus();
        status.setCode(code);
        status.setLabel(label);
        return status;
    }

    private DataIntegrityViolationException constraintViolation(String indexName) {
        return new DataIntegrityViolationException(
                "could not execute statement",
                new SQLException("duplicate key value violates unique constraint \"" + indexName + "\"")
        );
    }
}
