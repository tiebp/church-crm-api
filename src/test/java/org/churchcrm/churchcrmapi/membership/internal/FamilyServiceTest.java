package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;
import org.churchcrm.churchcrmapi.crosscutting.web.InvalidSortException;
import org.churchcrm.churchcrmapi.membership.*;
import org.churchcrm.churchcrmapi.membership.internal.families.*;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyConflictException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyNameAlreadyExistsException;
import org.churchcrm.churchcrmapi.membership.internal.families.errors.FamilyNotFoundException;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilyNameConflictResolver;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilyRosterSort;
import org.churchcrm.churchcrmapi.membership.internal.families.resolvers.FamilySortResolver;
import org.churchcrm.churchcrmapi.membership.internal.people.*;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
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

    @Mock
    private PersonRepository personRepository;

    @Spy
    private PersonMapper personMapper = new PersonMapperImpl();

    @Spy
    private FamilyMapper mapper = new FamilyMapperImpl(personMapper);

    @Spy
    private FamilySortResolver familySortResolver = new FamilySortResolver();

    private FamilyService service;

    @BeforeEach
    void setUp() {
        service = new FamilyService(
                repository,
                personRepository,
                mapper,
                familySortResolver,
                List.of(new FamilyNameConflictResolver()));
    }

    @Test
    void createScopesFamilyToChurchAndReturnsCreatedDto() {
        UUID churchId = UUID.randomUUID();
        var dto = new PostFamilyDto(
                "  Doe  ",
                new PostFamilyAddressDto("123 Main Street", "Suite 100", "Springfield", "Illinois", "United States", "62701"),
                LocalDate.of(2005, 6, 18));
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
        var dto = new PostFamilyDto("Doe", null, null);
        when(repository.existsByChurchIdAndNameIgnoreCase(churchId, "Doe")).thenReturn(true);

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(FamilyNameAlreadyExistsException.class)
                .extracting(ex -> ((ConflictException) ex).getConflictType())
                .isEqualTo("name");

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createMapsUniqueIndexRaceToConflict() {
        UUID churchId = UUID.randomUUID();
        var dto = new PostFamilyDto("Doe", null, null);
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
        var dto = new PostFamilyDto("Doe", null, null);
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
        var dto = new PostFamilyDto("Doe", null, null);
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
    void createUsesOnlyFamilyRepository() {
        UUID churchId = UUID.randomUUID();
        var dto = new PostFamilyDto("Doe", null, null);
        when(repository.saveAndFlush(any(Family.class))).thenAnswer(invocation -> {
            Family saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        service.create(dto, churchId);

        verify(repository).existsByChurchIdAndNameIgnoreCase(churchId, "Doe");
        verify(repository).saveAndFlush(any(Family.class));
        verifyNoMoreInteractions(repository);
    }

    @Test
    void getByIdLoadsFamilyAndRosterInChurchScope() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        Family family = family(churchId, familyId, "Doe Family");
        when(repository.findByChurchIdAndId(churchId, familyId))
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
        when(personRepository.findByChurchIdAndFamilyId(churchId, familyId, FamilyRosterSort.ORDER))
                .thenReturn(roster);

        var result = service.getById(familyId, churchId);

        assertThat(result.id()).isEqualTo(familyId);
        assertThat(result.people()).extracting(PersonDto::id)
                .containsExactly(otherId, childZoeId, wifeId, husbandId, childAmyId);
        assertThat(result.people()).extracting(PersonDto::familyName)
                .containsOnly("Doe Family");
        assertThat(result.people()).extracting(person -> person.membershipInfo().statusLabel())
                .containsExactly(null, "Member", "Guest", "Member", "Member");
        verify(repository).findByChurchIdAndId(churchId, familyId);
        verify(personRepository).findByChurchIdAndFamilyId(churchId, familyId, FamilyRosterSort.ORDER);
        verifyNoMoreInteractions(repository, personRepository);
    }

    @Test
    void getByIdReturnsEmptyRosterForFamilyWithoutPeople() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchId, familyId))
                .thenReturn(Optional.of(family(churchId, familyId, "Doe Family")));
        when(personRepository.findByChurchIdAndFamilyId(churchId, familyId, FamilyRosterSort.ORDER))
                .thenReturn(List.of());

        var result = service.getById(familyId, churchId);

        assertThat(result.people()).isEmpty();
    }

    @Test
    void getByIdReturnsNotFoundForMissingFamily() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchId, familyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(familyId, churchId))
                .isInstanceOf(FamilyNotFoundException.class);
        verifyNoInteractions(personRepository);
    }

    @Test
    void getByIdReturnsNotFoundForFamilyInAnotherChurch() {
        UUID churchX = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchX, familyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(familyId, churchX))
                .isInstanceOf(FamilyNotFoundException.class);
        verifyNoInteractions(personRepository);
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
