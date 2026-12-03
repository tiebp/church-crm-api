package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.crosscutting.web.NotFoundException;
import org.churchcrm.churchcrmapi.crosscutting.web.ValidationException;
import org.churchcrm.churchcrmapi.membership.CreatePersonDto;
import org.churchcrm.churchcrmapi.membership.PersonContactInfoDto;
import org.churchcrm.churchcrmapi.membership.PersonMembershipInfoDto;
import org.churchcrm.churchcrmapi.membership.PersonNameDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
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

    @InjectMocks
    private PersonService service;

    @Test
    void createSeedsResolvesValidatesPersistsAndReturnsCreatedDto() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        UUID personId = UUID.randomUUID();
        arrangeSuccessfulLookups(churchId, familyId);
        arrangeSavedPerson(personId);

        var dto = validPerson();

        var result = service.create(dto, familyId, churchId);

        assertThat(result.id()).isEqualTo(personId);
        assertThat(result.churchId()).isEqualTo(churchId);
        assertThat(result.familyId()).isEqualTo(familyId);
        assertThat(result.familyName()).isEqualTo("Doe Family");
        assertThat(result.name()).isEqualTo(new PersonNameDto("Jane", "Ann", "Doe"));
        assertThat(result.familyRole()).isEqualTo("wife");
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
        order.verify(familyRepository).findById(familyId);
        order.verify(membershipStatusRepository).findByChurchIdAndCodeAndActiveTrue(churchId, "member");
        order.verify(repository).saveAndFlush(any(Person.class));
    }

    @Test
    void createPersistsSocialNetworksOnThePersonBeforeSave() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeSuccessfulLookups(churchId, familyId);
        arrangeSavedPerson(UUID.randomUUID());

        service.create(validPerson(), familyId, churchId);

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

        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                null,
                null,
                new PersonMembershipInfoDto("member", null, null, null));

        var result = service.create(dto, familyId, churchId);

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

        var dto = new CreatePersonDto(
                new PersonNameDto("   ", "  ", "  Doe  "),
                "other",
                null,
                new PersonContactInfoDto("   ", "", " ", "  ", null),
                new PersonMembershipInfoDto("member", null, null, null));

        var result = service.create(dto, familyId, churchId);

        assertThat(result.name().firstName()).isNull();
        assertThat(result.name().middleName()).isNull();
        assertThat(result.name().lastName()).isEqualTo("Doe");
        assertThat(result.contactInfo().cellPhone()).isNull();
        assertThat(result.contactInfo().homePhone()).isNull();
        assertThat(result.contactInfo().workPhone()).isNull();
        assertThat(result.contactInfo().email()).isNull();
    }

    @Test
    void createRejectsUnknownStatusAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeFamily(churchId, familyId);
        when(membershipStatusRepository.findByChurchIdAndCodeAndActiveTrue(churchId, "unknown"))
                .thenReturn(Optional.empty());

        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                null,
                null,
                new PersonMembershipInfoDto("unknown", null, null, null));

        assertThatThrownBy(() -> service.create(dto, familyId, churchId))
                .isInstanceOf(ValidationException.class)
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

        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                null,
                null,
                new PersonMembershipInfoDto("member", null, null, null));

        assertThatThrownBy(() -> service.create(dto, familyId, churchId))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("membershipInfo.statusCode"));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createRejectsFutureDateOfBirthAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeSuccessfulLookups(churchId, familyId);

        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                LocalDate.now().plusDays(1),
                null,
                new PersonMembershipInfoDto("member", null, null, null));

        assertThatThrownBy(() -> service.create(dto, familyId, churchId))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("dateOfBirth"));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createRejectsFutureMembershipDatesAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeSuccessfulLookups(churchId, familyId);
        LocalDate future = LocalDate.now().plusDays(1);

        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                null,
                null,
                new PersonMembershipInfoDto("member", future, null, null));

        assertThatThrownBy(() -> service.create(dto, familyId, churchId))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("membershipInfo.baptismDate"));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createRejectsUnknownSocialNetworkAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeSuccessfulLookups(churchId, familyId);

        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                null,
                new PersonContactInfoDto(null, null, null, null, Map.of("myspace", "jane.doe")),
                new PersonMembershipInfoDto("member", null, null, null));

        assertThatThrownBy(() -> service.create(dto, familyId, churchId))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("contactInfo.socialNetwork"));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createRejectsBlankSocialNetworkHandleAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeSuccessfulLookups(churchId, familyId);

        var dto = new CreatePersonDto(
                new PersonNameDto(null, null, "Doe"),
                "other",
                null,
                new PersonContactInfoDto(null, null, null, null, Map.of("facebook", "   ")),
                new PersonMembershipInfoDto("member", null, null, null));

        assertThatThrownBy(() -> service.create(dto, familyId, churchId))
                .isInstanceOf(ValidationException.class)
                .satisfies(ex -> assertThat(((ValidationException) ex).getFieldErrors())
                        .containsKey("contactInfo.socialNetwork"));

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createReturnsNotFoundForFamilyInAnotherChurchAndPersistsNothing() {
        UUID churchX = UUID.randomUUID();
        UUID churchY = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        arrangeFamily(churchY, familyId);

        assertThatThrownBy(() -> service.create(validPerson(), familyId, churchX))
                .isInstanceOf(NotFoundException.class);

        verifyNoInteractions(repository, membershipStatusRepository);
    }

    @Test
    void createReturnsNotFoundForMissingFamilyAndPersistsNothing() {
        UUID churchId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        when(familyRepository.findById(familyId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(validPerson(), familyId, churchId))
                .isInstanceOf(NotFoundException.class);

        verifyNoInteractions(repository, membershipStatusRepository);
    }

    private void arrangeSuccessfulLookups(UUID churchId, UUID familyId) {
        when(statusSeeder.seed(churchId)).thenReturn(6);
        arrangeFamily(churchId, familyId);
        MembershipStatus status = new MembershipStatus();
        status.setChurchId(churchId);
        status.setCode("member");
        status.setLabel("Member");
        when(membershipStatusRepository.findByChurchIdAndCodeAndActiveTrue(churchId, "member"))
                .thenReturn(Optional.of(status));
    }

    private void arrangeFamily(UUID churchId, UUID familyId) {
        Family family = new Family();
        family.setId(familyId);
        family.setChurchId(churchId);
        family.setName("Doe Family");
        when(familyRepository.findById(familyId)).thenReturn(Optional.of(family));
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

    private CreatePersonDto validPerson() {
        return new CreatePersonDto(
                new PersonNameDto("Jane", "Ann", "Doe"),
                "wife",
                LocalDate.of(1985, 4, 12),
                new PersonContactInfoDto(
                        "+1 555 0100", null, null, "jane.doe@example.com",
                        Map.of("facebook", "jane.doe", "instagram", "janedoe")),
                new PersonMembershipInfoDto(
                        "member",
                        LocalDate.of(2000, 1, 1),
                        LocalDate.of(2010, 6, 20),
                        LocalDate.of(2019, 1, 1)));
    }
}
