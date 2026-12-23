package org.churchcrm.churchcrmapi.membership.internal.roles;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.churchcrm.churchcrmapi.crosscutting.web.ConflictSafeSave;
import org.churchcrm.churchcrmapi.crosscutting.web.ConstraintViolationResolver;
import org.churchcrm.churchcrmapi.membership.CreateFamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.FamilyRoleDto;
import org.churchcrm.churchcrmapi.membership.internal.roles.errors.FamilyRoleCodeAlreadyExistsException;
import org.churchcrm.churchcrmapi.membership.internal.roles.errors.FamilyRoleConflictException;
import org.churchcrm.churchcrmapi.membership.internal.roles.errors.FamilyRoleNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Service for FamilyRole operations.
 * Internal to the module.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class FamilyRoleService {

    private final FamilyRoleRepository repository;
    private final FamilyRoleMapper mapper;
    private final List<ConstraintViolationResolver<CreateFamilyRoleDto>> conflictResolvers;

    /**
     * Lists all family roles for a church, including inactive ones, ordered by sortOrder.
     */
    public List<FamilyRoleDto> list(UUID churchId) {
        return repository
                .findByChurchIdOrderBySortOrderAsc(churchId)
                .stream()
                .map(mapper::toDto)
                .toList();
    }

    /**
     * Gets a family role by id scoped to the caller's church.
     * Returns 404 when the role does not exist or belongs to another church.
     */
    public FamilyRoleDto getById(UUID id, UUID churchId) {
        return repository.findByChurchIdAndId(churchId, id)
                .map(mapper::toDto)
                .orElseThrow(() -> new FamilyRoleNotFoundException(id));
    }

    /**
     * Creates a custom family role for the caller's church.
     * Pre-checks provide friendly conflicts; the flush maps unique-index races to 409.
     */
    @Transactional
    public FamilyRoleDto create(CreateFamilyRoleDto dto, UUID churchId) {
        if (repository.existsByChurchIdAndCodeIgnoreCase(churchId, dto.code())) {
            throw new FamilyRoleCodeAlreadyExistsException(dto.code());
        }

        FamilyRole entity = mapper.toEntity(dto);
        entity.setChurchId(churchId);
        entity.setSortOrder(dto.sortOrder() != null ? dto.sortOrder() : 0);
        entity.setActive(true);

        FamilyRole saved = ConflictSafeSave.saveAndFlush(
                () -> repository.saveAndFlush(entity),
                dto,
                conflictResolvers,
                new FamilyRoleConflictException());

        log.info("Created FamilyRole: id={}, code={}, church={}", saved.getId(), saved.getCode(), churchId);

        return mapper.toDto(saved);
    }
}
