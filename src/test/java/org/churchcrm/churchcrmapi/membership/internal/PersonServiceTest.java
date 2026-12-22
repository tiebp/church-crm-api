package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.crosscutting.web.AggregateValidationException;
import org.churchcrm.churchcrmapi.crosscutting.web.InvalidSortException;
import org.churchcrm.churchcrmapi.crosscutting.web.NotFoundException;
import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;
import org.churchcrm.churchcrmapi.membership.FamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.PersonNameDto;
import org.churchcrm.churchcrmapi.membership.PersonSearchFilter;
import org.churchcrm.churchcrmapi.membership.PostPersonContactInfoDto;
import org.churchcrm.churchcrmapi.membership.PostPersonDto;
import org.churchcrm.churchcrmapi.membership.PostPersonMembershipInfoDto;
import org.churchcrm.churchcrmapi.membership.PostPersonNameDto;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.families.FamilyRepository;
import org.churchcrm.churchcrmapi.membership.internal.people.*;
import org.churchcrm.churchcrmapi.membership.internal.people.errors.*;
import org.churchcrm.churchcrmapi.membership.internal.people.resolvers.PersonSortResolver;
import org.churchcrm.churchcrmapi.membership.internal.people.validators.*;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatusRepository;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatusSeeder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PersonServiceTest {

    @Mock
    private PersonRepository repository;

    @Mock
    private FamilyRepository familyRepository;

    @Mock
    private MembershipStatusRepository membershipStatusRepository;

    @Mock
    private MembershipStatusSeeder statusSeeder;

    @Spy
    private PersonMapper mapper = new PersonMapperImpl();

    @Spy
    private PersonSortResolver personSortResolver = new PersonSortResolver();

    private PersonService service;

    @BeforeEach
    void setUp() {
        service = new PersonService(
                repository,
                familyRepository,
                membershipStatusRepository,
                statusSeeder,
                mapper,
                personSortResolver,
                List.of(
                        new MissingFamilyIdRule(),
                        new DateOfBirthNotInFutureRule(),
                        new BaptismDateNotInFutureRule(),
                        new MembershipDateNotInFutureRule(),
                        new FriendDateNotInFutureRule(),
                        new SocialNetworkRule()));
    }

    @Test
    void createValidatesSeedsResolvesPersistsAndReturnsCreatedDto() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID personId = UUID.randomUUID();
        arrangeSuccessfulLookups(churchId, familyId);
        arrangeSavedPerson(personId);

        var dto = validPerson(familyId);

        var result = service.create(dto, churchId);

        assertThat(result.id()).isEqualTo(personId);
        assertThat(result.churchId()).isEqualTo(churchId);
        assertThat(result.familyId()).isEqualTo(familyId);
        assertThat(result.familyName()).isEqualTo("Doe Family");
        assertThat(result.name()).isEqualTo(new PersonNameDto("Jane", "Ann", "Doe"));
        assertThat(result.familyRole()).isEqualTo(FamilyRoleDto.WIFE);
        assertThat(result.dateOfBirth()).isEqualTo(LocalDate.of(1985, 4, 12));
        assertThat(result.contactInfo().cellPhone()).isEqualTo("+1 555 0100");
        assertThat(result.contactInfo().socialNetwork())
                .containsEntry("facebook", "jane.doe")
                .containsEntry("instagram", "janedoe");
        assertThat(result.membershipInfo().statusCode()).isEqualTo("member");
        assertThat(result.membershipInfo().statusLabel()).isEqualTo("Member");
        assertThat(result.createdBy()).isEqualTo("user");
        assertThat(result.createdAt()).isNotNull();
        assertThat(result.updatedBy()).isEqualTo("user");
        assertThat(result.updatedAt()).isNotNull();

        InOrder order = inOrder(statusSeeder, familyRepository, membershipStatusRepository, repository);
        order.verify(statusSeeder).seed(churchId);
        order.verify(familyRepository).findByChurchIdAndId(churchId, familyId);
        order.verify(membershipStatusRepository).findByChurchIdAndCodeAndActiveTrue(churchId, "member");
        order.verify(repository).saveAndFlush(any(Person.class));
    }

    @Test
    void createPersistsSocialNetworksOnThePersonBeforeSave() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeSuccessfulLookups(churchId, familyId);
        arrangeSavedPerson(UUID.randomUUID());

        service.create(validPerson(familyId), churchId);

        ArgumentCaptor<Person> captor = ArgumentCaptor.forClass(Person.class);
        verify(repository).saveAndFlush(captor.capture());

        assertThat(captor.getValue().getContactInfo().getSocialNetworks())
                .containsEntry("facebook", "jane.doe")
                .containsEntry("instagram", "janedoe");
    }

    @Test
    void createLeavesOmittedDatesNull() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeSuccessfulLookups(churchId, familyId);
        arrangeSavedPerson(UUID.randomUUID());

        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                null,
                new PostPersonMembershipInfoDto("member", null, null, null));

        var result = service.create(dto, churchId);

        assertThat(result.dateOfBirth()).isNull();
        assertThat(result.contactInfo()).isNull();
        assertThat(result.membershipInfo().baptismDate()).isNull();
        assertThat(result.membershipInfo().membershipDate()).isNull();
        assertThat(result.membershipInfo().friendDate()).isNull();
    }

    @Test
    void createReturnsNormalizedBlankOptionalValuesAsNull() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeSuccessfulLookups(churchId, familyId);
        arrangeSavedPerson(UUID.randomUUID());

        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto("   ", "  ", "  Doe  "),
                FamilyRoleDto.OTHER,
                null,
                new PostPersonContactInfoDto("   ", "", " ", "  ", null),
                new PostPersonMembershipInfoDto("member", null, null, null));

        var result = service.create(dto, churchId);

        assertThat(result.name().firstName()).isNull();
        assertThat(result.name().middleName()).isNull();
        assertThat(result.name().lastName()).isEqualTo("Doe");
        assertThat(result.contactInfo().cellPhone()).isNull();
        assertThat(result.contactInfo().homePhone()).isNull();
        assertThat(result.contactInfo().workPhone()).isNull();
        assertThat(result.contactInfo().email()).isNull();
    }

    @Test
    void createRejectsMissingFamilyIdAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        var dto = new PostPersonDto(
                null,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                null,
                new PostPersonMembershipInfoDto("member", null, null, null));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(MissingFamilyIdException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("familyId"));

        verifyNoInteractions(statusSeeder, familyRepository, membershipStatusRepository, repository);
    }

    @Test
    void createRejectsUnknownStatusAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeFamily(churchId, familyId);
        when(membershipStatusRepository.findByChurchIdAndCodeAndActiveTrue(churchId, "unknown"))
                .thenReturn(Optional.empty());

        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                null,
                new PostPersonMembershipInfoDto("unknown", null, null, null));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(InvalidMembershipStatusException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("membershipInfo.statusCode"));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createRejectsInactiveStatusAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeFamily(churchId, familyId);
        when(membershipStatusRepository.findByChurchIdAndCodeAndActiveTrue(churchId, "member"))
                .thenReturn(Optional.empty());

        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                null,
                new PostPersonMembershipInfoDto("member", null, null, null));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(InvalidMembershipStatusException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("membershipInfo.statusCode"));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createRejectsFutureDateOfBirthAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();

        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                LocalDate.now().plusDays(1),
                null,
                new PostPersonMembershipInfoDto("member", null, null, null));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(DateOfBirthInFutureException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("dateOfBirth"));

        verifyNoInteractions(statusSeeder, familyRepository, membershipStatusRepository, repository);
    }

    @Test
    void createRejectsFutureMembershipDatesAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        LocalDate future = LocalDate.now().plusDays(1);

        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                null,
                new PostPersonMembershipInfoDto("member", future, null, null));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(BaptismDateInFutureException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("membershipInfo.baptismDate"));

        verifyNoInteractions(statusSeeder, familyRepository, membershipStatusRepository, repository);
    }

    @Test
    void createRejectsFutureMembershipDateAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        LocalDate future = LocalDate.now().plusDays(1);

        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                null,
                new PostPersonMembershipInfoDto("member", null, future, null));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(MembershipDateInFutureException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("membershipInfo.membershipDate"));

        verifyNoInteractions(statusSeeder, familyRepository, membershipStatusRepository, repository);
    }

    @Test
    void createRejectsFutureFriendDateAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        LocalDate future = LocalDate.now().plusDays(1);

        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                null,
                new PostPersonMembershipInfoDto("member", null, null, future));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(FriendDateInFutureException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("membershipInfo.friendDate"));

        verifyNoInteractions(statusSeeder, familyRepository, membershipStatusRepository, repository);
    }

    @Test
    void createRejectsUnknownSocialNetworkAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();

        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                new PostPersonContactInfoDto(null, null, null, null, Map.of("myspace", "jane.doe")),
                new PostPersonMembershipInfoDto("member", null, null, null));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(InvalidSocialNetworkException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("contactInfo.socialNetwork"));

        verifyNoInteractions(statusSeeder, familyRepository, membershipStatusRepository, repository);
    }

    @Test
    void createRejectsBlankSocialNetworkHandleAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();

        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                null,
                new PostPersonContactInfoDto(null, null, null, null, Map.of("facebook", "   ")),
                new PostPersonMembershipInfoDto("member", null, null, null));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(InvalidSocialNetworkException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("contactInfo.socialNetwork"));

        verifyNoInteractions(statusSeeder, familyRepository, membershipStatusRepository, repository);
    }

    @Test
    void createAggregatesIndependentValidationFailuresAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        LocalDate future = LocalDate.now().plusDays(1);

        var dto = new PostPersonDto(
                familyId,
                new PostPersonNameDto(null, null, "Doe"),
                FamilyRoleDto.OTHER,
                future,
                new PostPersonContactInfoDto(
                        null, null, null, null, Map.of("myspace", "jane.doe")),
                new PostPersonMembershipInfoDto("member", future, null, null));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(AggregateValidationException.class)
                .satisfies(ex -> {
                    ValidationException validationException = (ValidationException) ex;

                    assertThat(validationException.getFieldErrors())
                            .containsKeys(
                                    "dateOfBirth",
                                    "membershipInfo.baptismDate",
                                    "contactInfo.socialNetwork");
                    assertThat(validationException.getErrors()).hasSize(3);
                });

        verifyNoInteractions(statusSeeder, familyRepository, membershipStatusRepository, repository);
    }

    @Test
    void createReturnsNotFoundForFamilyInAnotherChurchAndPersistsNothing() {
        UUID churchX = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        when(familyRepository.findByChurchIdAndId(churchX, familyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(validPerson(familyId), churchX))
                .isInstanceOf(NotFoundException.class);

        verifyNoInteractions(repository, membershipStatusRepository);
    }

    @Test
    void createReturnsNotFoundForMissingFamilyAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        when(familyRepository.findByChurchIdAndId(churchId, familyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(validPerson(familyId), churchId))
                .isInstanceOf(NotFoundException.class);

        verifyNoInteractions(repository, membershipStatusRepository);
    }

    @Test
    void getByIdReturnsPersonWithResolvedFamilyNameAndStatusLabel() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID personId = UUID.randomUUID();
        Person person = person(churchId, familyId, personId, "member");
        person.setFamily(family(churchId, familyId, "Doe Family"));
        person.setMembershipStatus(status("member", "Member"));
        when(repository.findByChurchIdAndId(churchId, personId)).thenReturn(Optional.of(person));

        var result = service.getById(personId, churchId);

        assertThat(result.id()).isEqualTo(personId);
        assertThat(result.familyId()).isEqualTo(familyId);
        assertThat(result.familyName()).isEqualTo("Doe Family");
        assertThat(result.membershipInfo().statusCode()).isEqualTo("member");
        assertThat(result.membershipInfo().statusLabel()).isEqualTo("Member");
        verifyNoInteractions(familyRepository, membershipStatusRepository);
    }

    @Test
    void getByIdResolvesInactiveStatusLabels() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID personId = UUID.randomUUID();
        Person person = person(churchId, familyId, personId, "retired");
        person.setFamily(family(churchId, familyId, "Doe Family"));
        MembershipStatus inactive = status("retired", "Retired");
        inactive.setActive(false);
        person.setMembershipStatus(inactive);
        when(repository.findByChurchIdAndId(churchId, personId))
                .thenReturn(Optional.of(person));

        var result = service.getById(personId, churchId);

        assertThat(result.membershipInfo().statusLabel()).isEqualTo("Retired");
        verifyNoInteractions(familyRepository, membershipStatusRepository);
    }

    @Test
    void getByIdReturnsNullLabelWhenStatusIsNotConfigured() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID personId = UUID.randomUUID();
        Person person = person(churchId, familyId, personId, "missing");
        person.setFamily(family(churchId, familyId, "Doe Family"));
        when(repository.findByChurchIdAndId(churchId, personId))
                .thenReturn(Optional.of(person));

        var result = service.getById(personId, churchId);

        assertThat(result.membershipInfo().statusLabel()).isNull();
        verifyNoInteractions(familyRepository, membershipStatusRepository);
    }

    @Test
    void getByIdReturnsNullFamilyNameWhenFamilyIsMissing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID personId = UUID.randomUUID();
        Person person = person(churchId, familyId, personId, "member");
        person.setMembershipStatus(status("member", "Member"));
        when(repository.findByChurchIdAndId(churchId, personId))
                .thenReturn(Optional.of(person));

        var result = service.getById(personId, churchId);

        assertThat(result.familyName()).isNull();
        verifyNoInteractions(familyRepository, membershipStatusRepository);
    }

    @Test
    void getByIdReturnsNotFoundForMissingPerson() {
        UUID churchId = UUID.randomUUID();
        UUID personId = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchId, personId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(personId, churchId))
                .isInstanceOf(PersonNotFoundException.class);

        verifyNoInteractions(familyRepository, membershipStatusRepository);
    }

    @Test
    void getByIdReturnsNotFoundForPersonInAnotherChurch() {
        UUID churchX = UUID.randomUUID();
        UUID personId = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchX, personId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(personId, churchX))
                .isInstanceOf(PersonNotFoundException.class);

        verifyNoInteractions(familyRepository, membershipStatusRepository);
    }

    @Test
    void searchReturnsPageWithJoinedFamilyAndStatusLabels() {
        UUID churchId = UUID.randomUUID();
        UUID doeFamilyId = UUID.randomUUID();
        UUID smithFamilyId = UUID.randomUUID();
        Person jane = person(churchId, doeFamilyId, UUID.randomUUID(), "member");
        jane.setName(new PersonName("Jane", "Ann", "Doe"));
        jane.setFamilyRole(FamilyRole.WIFE);
        jane.setFamily(family(churchId, doeFamilyId, "Doe Family"));
        jane.setMembershipStatus(status("member", "Member"));
        Person john = person(churchId, smithFamilyId, UUID.randomUUID(), "guest");
        john.setName(new PersonName("John", null, "Smith"));
        john.setFamilyRole(FamilyRole.HUSBAND);
        john.setFamily(family(churchId, smithFamilyId, "Smith Family"));
        john.setMembershipStatus(status("guest", "Guest"));

        Page<Person> page = new PageImpl<>(
                List.of(jane, john),
                PageRequest.of(0, 20),
                2);
        when(repository.findAll(
                ArgumentMatchers.<Specification<Person>>any(),
                any(Pageable.class))).thenReturn(page);

        var result = service.search(
                new PersonSearchFilter("  ", null, null, null),
                PageRequest.of(0, 20),
                churchId);

        assertThat(result.content()).hasSize(2);
        assertThat(result.content().getFirst().id()).isEqualTo(jane.getId());
        assertThat(result.content().getFirst().familyId()).isEqualTo(doeFamilyId);
        assertThat(result.content().getFirst().familyName()).isEqualTo("Doe Family");
        assertThat(result.content().getFirst().name())
                .isEqualTo(new PersonNameDto("Jane", "Ann", "Doe"));
        assertThat(result.content().getFirst().familyRole()).isEqualTo(FamilyRoleDto.WIFE);
        assertThat(result.content().getFirst().membershipInfo().statusCode()).isEqualTo("member");
        assertThat(result.content().getFirst().membershipInfo().statusLabel()).isEqualTo("Member");
        assertThat(result.content().get(1).familyName()).isEqualTo("Smith Family");
        assertThat(result.content().get(1).membershipInfo().statusLabel()).isEqualTo("Guest");
        assertThat(result.page()).isZero();
        assertThat(result.size()).isEqualTo(20);
        assertThat(result.totalElements()).isEqualTo(2);
        assertThat(result.totalPages()).isEqualTo(1);
        assertThat(result.first()).isTrue();
        assertThat(result.last()).isTrue();

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(
                ArgumentMatchers.<Specification<Person>>any(),
                pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort()).isEqualTo(
                Sort.by(Sort.Order.asc("audit.updatedAt")));
    }

    @Test
    void searchResolvesInactiveStatusLabels() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        Person person = person(churchId, familyId, UUID.randomUUID(), "retired");
        person.setFamily(family(churchId, familyId, "Doe Family"));
        MembershipStatus retired = status("retired", "Retired");
        retired.setActive(false);
        person.setMembershipStatus(retired);
        when(repository.findAll(
                ArgumentMatchers.<Specification<Person>>any(),
                any(Pageable.class))).thenReturn(new PageImpl<>(
                List.of(person),
                PageRequest.of(0, 20),
                1));

        var result = service.search(
                new PersonSearchFilter(null, null, null, null),
                PageRequest.of(0, 20, Sort.by("name").ascending()),
                churchId);

        assertThat(result.content().getFirst().membershipInfo().statusLabel()).isEqualTo("Retired");
    }

    @Test
    void searchReturnsEmptyPageWithoutFollowUpLookups() {
        UUID churchId = UUID.randomUUID();
        when(repository.findAll(
                ArgumentMatchers.<Specification<Person>>any(),
                any(Pageable.class))).thenReturn(Page.empty(PageRequest.of(0, 20)));

        var result = service.search(
                new PersonSearchFilter("missing", null, null, "unknown"),
                PageRequest.of(0, 20),
                churchId);

        assertThat(result.content()).isEmpty();
        assertThat(result.totalElements()).isZero();
        verifyNoInteractions(familyRepository, membershipStatusRepository);
    }

    @Test
    void searchMapsNameDescendingSortToEntityPaths() {
        UUID churchId = UUID.randomUUID();
        when(repository.findAll(
                ArgumentMatchers.<Specification<Person>>any(),
                any(Pageable.class))).thenReturn(Page.empty(PageRequest.of(0, 20)));

        service.search(
                new PersonSearchFilter(null, null, null, null),
                PageRequest.of(0, 20, Sort.by("name").descending()),
                churchId);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(
                ArgumentMatchers.<Specification<Person>>any(),
                pageableCaptor.capture());
        assertThat(pageableCaptor.getValue().getSort()).isEqualTo(Sort.by(
                Sort.Order.desc("name.lastName"),
                Sort.Order.desc("name.firstName"),
                Sort.Order.asc("audit.updatedAt")));
    }

    @Test
    void searchRejectsInvalidSortBeforeQuerying() {
        UUID churchId = UUID.randomUUID();

        assertThatThrownBy(() -> service.search(
                new PersonSearchFilter(null, null, null, null),
                PageRequest.of(0, 20, Sort.by("churchId")),
                churchId))
                .isInstanceOf(InvalidSortException.class)
                .satisfies(ex -> assertThat(((InvalidSortException) ex).getAllowedFields())
                        .contains("name"));

        verifyNoInteractions(repository);
    }

    private void arrangeSuccessfulLookups(UUID churchId, UUID familyId) {
        when(statusSeeder.seed(churchId)).thenReturn(6);
        arrangeFamily(churchId, familyId);
        when(membershipStatusRepository.findByChurchIdAndCodeAndActiveTrue(churchId, "member"))
                .thenReturn(Optional.of(status("member", "Member")));
    }

    private void arrangeFamily(UUID churchId, UUID familyId) {
        when(familyRepository.findByChurchIdAndId(churchId, familyId))
                .thenReturn(Optional.of(family(churchId, familyId, "Doe Family")));
    }

    private Family family(UUID churchId, UUID familyId, String name) {
        Family family = new Family();
        family.setId(familyId);
        family.setChurchId(churchId);
        family.setName(name);
        return family;
    }

    private MembershipStatus status(String code, String label) {
        MembershipStatus status = new MembershipStatus();
        status.setCode(code);
        status.setLabel(label);
        status.setActive(true);
        return status;
    }

    private Person person(UUID churchId, UUID familyId, UUID personId, String statusCode) {
        Person person = new Person();
        person.setId(personId);
        person.setChurchId(churchId);
        person.setFamilyId(familyId);
        person.setName(new PersonName("Jane", "Ann", "Doe"));
        person.setFamilyRole(FamilyRole.WIFE);
        person.setMembershipInfo(new PersonMembershipInfo(statusCode, null, null, null));
        return person;
    }

    private void arrangeSavedPerson(UUID personId) {
        when(repository.saveAndFlush(any(Person.class))).thenAnswer(invocation -> {
            Person saved = invocation.getArgument(0);
            saved.setId(personId);
            var audit = new Audit();
            audit.setCreatedBy("user");
            audit.setCreatedAt(Instant.parse("2026-01-01T10:00:00Z"));
            audit.setUpdatedBy("user");
            audit.setUpdatedAt(Instant.parse("2026-01-01T10:00:00Z"));
            saved.setAudit(audit);
            return saved;
        });
    }

    private PostPersonDto validPerson(UUID familyId) {
        return new PostPersonDto(
                familyId,
                new PostPersonNameDto("Jane", "Ann", "Doe"),
                FamilyRoleDto.WIFE,
                LocalDate.of(1985, 4, 12),
                new PostPersonContactInfoDto(
                        "+1 555 0100", null, null, "jane.doe@example.com",
                        Map.of("facebook", "jane.doe", "instagram", "janedoe")),
                new PostPersonMembershipInfoDto(
                        "member",
                        LocalDate.of(2000, 1, 1),
                        LocalDate.of(2010, 6, 20),
                        LocalDate.of(2019, 1, 1)));
    }
}
