package org.churchcrm.churchcrmapi.organization.internal;

import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.organization.AddressDto;
import org.churchcrm.churchcrmapi.organization.CongregationDto;
import org.churchcrm.churchcrmapi.organization.CongregationSummaryDto;
import org.churchcrm.churchcrmapi.organization.PostCongregationDto;
import org.churchcrm.churchcrmapi.organization.internal.church.Church;
import org.churchcrm.churchcrmapi.organization.internal.church.ChurchRepository;
import org.churchcrm.churchcrmapi.organization.internal.church.errors.ChurchNotFoundException;
import org.churchcrm.churchcrmapi.organization.internal.congregation.Congregation;
import org.churchcrm.churchcrmapi.organization.internal.congregation.CongregationMapper;
import org.churchcrm.churchcrmapi.organization.internal.congregation.CongregationMapperImpl;
import org.churchcrm.churchcrmapi.organization.internal.congregation.CongregationRepository;
import org.churchcrm.churchcrmapi.organization.internal.congregation.CongregationService;
import org.churchcrm.churchcrmapi.organization.internal.congregation.errors.CongregationConflictException;
import org.churchcrm.churchcrmapi.organization.internal.congregation.errors.CongregationNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CongregationServiceTest {

    @Mock
    private CongregationRepository repository;

    @Mock
    private ChurchRepository churchRepository;

    private final CongregationMapper mapper = new CongregationMapperImpl();

    private CongregationService service;

    @BeforeEach
    void setUp() {
        service = new CongregationService(repository, churchRepository, mapper, List.of());
    }

    @Test
    void createScopesCongregationToChurchAndForcesNonMain() {
        UUID churchId = UUID.randomUUID();
        var church = new Church();
        church.setId(churchId);
        when(churchRepository.findById(churchId)).thenReturn(Optional.of(church));
        when(repository.saveAndFlush(any(Congregation.class))).thenAnswer(invocation -> {
            Congregation saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            var audit = new Audit();
            audit.setCreatedBy("admin");
            audit.setCreatedAt(Instant.parse("2026-01-01T10:00:00Z"));
            audit.setUpdatedBy("admin");
            audit.setUpdatedAt(Instant.parse("2026-01-01T10:00:00Z"));
            saved.setAudit(audit);
            return saved;
        });

        CongregationDto result = service.create(
                new PostCongregationDto("North Campus", new AddressDto("123 Main Street", null, "Springfield", "62701")),
                churchId);

        ArgumentCaptor<Congregation> savedCaptor = ArgumentCaptor.forClass(Congregation.class);
        verify(repository).saveAndFlush(savedCaptor.capture());
        Congregation persisted = savedCaptor.getValue();
        assertThat(persisted.getChurch()).isSameAs(church);
        assertThat(persisted.getIsMain()).isFalse();
        assertThat(persisted.getName()).isEqualTo("North Campus");
        assertThat(persisted.getAddress().getLine1()).isEqualTo("123 Main Street");

        assertThat(result.id()).isNotNull();
        assertThat(result.churchId()).isEqualTo(churchId);
        assertThat(result.name()).isEqualTo("North Campus");
        assertThat(result.isMain()).isFalse();
        assertThat(result.address()).isEqualTo(new AddressDto("123 Main Street", null, "Springfield", "62701"));
        assertThat(result.createdBy()).isEqualTo("admin");
        assertThat(result.createdAt()).isEqualTo(Instant.parse("2026-01-01T10:00:00Z"));
    }

    @Test
    void createRejectsMissingChurchWithoutSaving() {
        UUID churchId = UUID.randomUUID();
        when(churchRepository.findById(churchId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new PostCongregationDto("North Campus", null), churchId))
                .isInstanceOf(ChurchNotFoundException.class);

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createMapsConstraintViolationToTypedFallback() {
        UUID churchId = UUID.randomUUID();
        var church = new Church();
        church.setId(churchId);
        when(churchRepository.findById(churchId)).thenReturn(Optional.of(church));
        when(repository.saveAndFlush(any(Congregation.class)))
                .thenThrow(new DataIntegrityViolationException("constraint violated"));

        assertThatThrownBy(() -> service.create(new PostCongregationDto("North Campus", null), churchId))
                .isInstanceOf(CongregationConflictException.class);
    }

    @Test
    void listReturnsRepositoryOrderMappedToSummaries() {
        UUID churchId = UUID.randomUUID();
        var church = new Church();
        church.setId(churchId);
        var main = congregation(church, "Zion", true);
        var north = congregation(church, "North Campus", false);
        when(repository.findByChurchIdOrderByIsMainDescNameAscIdAsc(churchId))
                .thenReturn(List.of(main, north));

        List<CongregationSummaryDto> result = service.list(churchId);

        assertThat(result).extracting(CongregationSummaryDto::name)
                .containsExactly("Zion", "North Campus");
        assertThat(result).extracting(CongregationSummaryDto::isMain)
                .containsExactly(true, false);
        assertThat(result).allSatisfy(dto -> assertThat(dto.churchId()).isEqualTo(churchId));
    }

    @Test
    void getByIdReturnsScopedCongregation() {
        UUID churchId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        var church = new Church();
        church.setId(churchId);
        var entity = congregation(church, "North Campus", false);
        entity.setId(id);
        when(repository.findByChurchIdAndId(churchId, id)).thenReturn(Optional.of(entity));

        CongregationDto result = service.getById(id, churchId);

        assertThat(result.id()).isEqualTo(id);
        assertThat(result.churchId()).isEqualTo(churchId);
    }

    @Test
    void getByIdRejectsUnknownOrCrossChurchCongregation() {
        UUID churchId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchId, id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(id, churchId))
                .isInstanceOf(CongregationNotFoundException.class);
    }

    @Test
    void findByIdAndChurchIdReturnsEmptyWhenScopedLookupMisses() {
        UUID churchId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchId, id)).thenReturn(Optional.empty());

        assertThat(service.findByIdAndChurchId(id, churchId)).isEmpty();
    }

    @Test
    void findByIdAndChurchIdReturnsContextMappedCongregation() {
        UUID churchId = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        var church = new Church();
        church.setId(churchId);
        var entity = congregation(church, "North Campus", false);
        entity.setId(id);
        when(repository.findByChurchIdAndId(churchId, id)).thenReturn(Optional.of(entity));

        assertThat(service.findByIdAndChurchId(id, churchId))
                .isPresent()
                .get()
                .extracting(CongregationDto::id)
                .isEqualTo(id);
    }

    @Test
    void findMainByChurchIdReturnsMainAndEmptyWhenMissing() {
        UUID churchId = UUID.randomUUID();
        var church = new Church();
        church.setId(churchId);
        var main = congregation(church, "Zion", true);
        when(repository.findByChurchIdAndIsMainTrue(churchId)).thenReturn(Optional.of(main));

        assertThat(service.findMainByChurchId(churchId))
                .isPresent()
                .get()
                .extracting(CongregationDto::isMain)
                .isEqualTo(true);

        UUID otherChurch = UUID.randomUUID();
        when(repository.findByChurchIdAndIsMainTrue(otherChurch)).thenReturn(Optional.empty());
        assertThat(service.findMainByChurchId(otherChurch)).isEmpty();
    }

    private Congregation congregation(Church church, String name, boolean isMain) {
        var congregation = new Congregation();
        congregation.setId(UUID.randomUUID());
        congregation.setName(name);
        congregation.setIsMain(isMain);
        congregation.setChurch(church);
        return congregation;
    }
}
