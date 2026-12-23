package org.churchcrm.churchcrmapi.membership.internal;

import org.churchcrm.churchcrmapi.crosscutting.web.ConflictException;
import org.churchcrm.churchcrmapi.membership.CreateFamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.FamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRole;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleMapper;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleMapperImpl;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleRepository;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRoleService;
import org.churchcrm.churchcrmapi.membership.internal.roles.errors.FamilyRoleCodeAlreadyExistsException;
import org.churchcrm.churchcrmapi.membership.internal.roles.errors.FamilyRoleConflictException;
import org.churchcrm.churchcrmapi.membership.internal.roles.errors.FamilyRoleNotFoundException;
import org.churchcrm.churchcrmapi.membership.internal.roles.resolvers.FamilyRoleCodeConflictResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.sql.SQLException;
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
class FamilyRoleServiceTest {

    @Mock
    private FamilyRoleRepository repository;

    @Spy
    private FamilyRoleMapper mapper = new FamilyRoleMapperImpl();

    private FamilyRoleService service;

    @BeforeEach
    void setUp() {
        service = new FamilyRoleService(
                repository,
                mapper,
                List.of(new FamilyRoleCodeConflictResolver()));
    }

    @Test
    void listReturnsRolesOrderedAndIncludesInactive() {
        UUID churchId = UUID.randomUUID();
        var first = role(churchId, "husband", "Husband", 0, true);
        var second = role(churchId, "wife", "Wife", 1, false);
        when(repository.findByChurchIdOrderBySortOrderAsc(churchId))
                .thenReturn(List.of(first, second));

        var result = service.list(churchId);

        assertThat(result).extracting(FamilyRoleDto::code)
                .containsExactly("husband", "wife");
        assertThat(result).extracting(FamilyRoleDto::label)
                .containsExactly("Husband", "Wife");
        assertThat(result).extracting(FamilyRoleDto::active)
                .containsExactly(true, false);
    }

    @Test
    void getByIdReturnsRoleScopedToChurch() {
        UUID churchId = UUID.randomUUID();
        var entity = role(churchId, "husband", "Husband", 0, true);
        when(repository.findByChurchIdAndId(churchId, entity.getId()))
                .thenReturn(Optional.of(entity));

        var result = service.getById(entity.getId(), churchId);

        assertThat(result.code()).isEqualTo("husband");
        assertThat(result.label()).isEqualTo("Husband");
        assertThat(result.churchId()).isEqualTo(churchId);
    }

    @Test
    void getByIdThrowsNotFoundForMissingOrCrossChurchRole() {
        UUID id = UUID.randomUUID();
        UUID churchId = UUID.randomUUID();
        when(repository.findByChurchIdAndId(churchId, id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(id, churchId))
                .isInstanceOf(FamilyRoleNotFoundException.class);
    }

    @Test
    void createAppliesDefaults() {
        UUID churchId = UUID.randomUUID();
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", null);
        when(repository.saveAndFlush(any(FamilyRole.class))).thenAnswer(invocation -> {
            FamilyRole saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        var result = service.create(dto, churchId);

        assertThat(result.churchId()).isEqualTo(churchId);
        assertThat(result.code()).isEqualTo("guardian");
        assertThat(result.label()).isEqualTo("Guardian");
        assertThat(result.sortOrder()).isZero();
        assertThat(result.active()).isTrue();
    }

    @Test
    void createPreservesExplicitSortOrder() {
        UUID churchId = UUID.randomUUID();
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", 40);
        when(repository.saveAndFlush(any(FamilyRole.class))).thenAnswer(invocation -> {
            FamilyRole saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });

        var result = service.create(dto, churchId);

        assertThat(result.sortOrder()).isEqualTo(40);
        assertThat(result.active()).isTrue();
    }

    @Test
    void createRejectsDuplicateCodeCaseInsensitively() {
        UUID churchId = UUID.randomUUID();
        var dto = new CreateFamilyRoleDto("Guardian", "Guardian", 40);
        when(repository.existsByChurchIdAndCodeIgnoreCase(churchId, "Guardian"))
                .thenReturn(true);

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(FamilyRoleCodeAlreadyExistsException.class)
                .extracting(ex -> ((ConflictException) ex).getConflictType())
                .isEqualTo("code");

        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void createMapsUniqueCodeIndexRaceToConflict() {
        UUID churchId = UUID.randomUUID();
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", 40);
        when(repository.saveAndFlush(any(FamilyRole.class)))
                .thenThrow(constraintViolation(FamilyRoleCodeConflictResolver.UNIQUE_CODE_INDEX));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(FamilyRoleCodeAlreadyExistsException.class)
                .extracting(ex -> ((ConflictException) ex).getConflictType())
                .isEqualTo("code");
    }

    @Test
    void createMapsUnknownConstraintRaceToGenericConflict() {
        UUID churchId = UUID.randomUUID();
        var dto = new CreateFamilyRoleDto("guardian", "Guardian", 40);
        when(repository.saveAndFlush(any(FamilyRole.class)))
                .thenThrow(constraintViolation("idx_other"));

        assertThatThrownBy(() -> service.create(dto, churchId))
                .isInstanceOf(FamilyRoleConflictException.class)
                .hasMessage("Family role conflicts with an existing record")
                .satisfies(ex -> {
                    ConflictException conflict = (ConflictException) ex;
                    assertThat(conflict.getConflictType()).isNull();
                    assertThat(conflict.getConflictValue()).isNull();
                });
    }

    private DataIntegrityViolationException constraintViolation(String indexName) {
        return new DataIntegrityViolationException(
                "could not execute statement",
                new SQLException("duplicate key value violates unique constraint \"" + indexName + "\"")
        );
    }

    private FamilyRole role(
            UUID churchId, String code, String label, int sortOrder, boolean active) {
        var role = new FamilyRole();
        role.setId(UUID.randomUUID());
        role.setChurchId(churchId);
        role.setCode(code);
        role.setLabel(label);
        role.setSortOrder(sortOrder);
        role.setActive(active);
        return role;
    }
}
