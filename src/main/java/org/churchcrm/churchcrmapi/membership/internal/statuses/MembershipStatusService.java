package org.churchcrm.churchcrmapi.membership.internal.statuses;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.churchcrm.churchcrmapi.crosscutting.web.ConflictSafeSave;
import org.churchcrm.churchcrmapi.crosscutting.web.ConstraintViolationResolver;
import org.churchcrm.churchcrmapi.membership.CreateMembershipStatusDto;
import org.churchcrm.churchcrmapi.membership.MembershipStatusDto;
import org.churchcrm.churchcrmapi.membership.internal.statuses.errors.MembershipStatusCodeAlreadyExistsException;
import org.churchcrm.churchcrmapi.membership.internal.statuses.errors.MembershipStatusConflictException;
import org.churchcrm.churchcrmapi.membership.internal.statuses.errors.MembershipStatusDefaultAlreadyExistsException;
import org.churchcrm.churchcrmapi.membership.internal.statuses.errors.MembershipStatusNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Service for MembershipStatus operations.
 * Internal to the module.
 */
@Service
@RequiredArgsConstructor
@Slf4j
@Transactional(readOnly = true)
public class MembershipStatusService {

    private final MembershipStatusRepository repository;
    private final MembershipStatusMapper mapper;
    private final List<ConstraintViolationResolver<CreateMembershipStatusDto>> conflictResolvers;

    /**
     * Lists all statuses for a church, including inactive ones, ordered by sortOrder.
     */
    public List<MembershipStatusDto> list(UUID churchId) {
        return repository
                .findByChurchIdOrderBySortOrderAsc(churchId)
                .stream()
                .map(mapper::toDto)
                .toList();
    }

    /**
     * Gets a status by id scoped to the caller's church.
     * Returns 404 when the status does not exist or belongs to another church.
     */
    public MembershipStatusDto getById(UUID id, UUID churchId) {
        return repository.findByChurchIdAndId(churchId, id)
                .map(mapper::toDto)
                .orElseThrow(() -> new MembershipStatusNotFoundException(id));
    }

    /**
     * Creates a custom status for the caller's church.
     * Pre-checks provide friendly conflicts; the flush maps unique-index races to 409.
     */
    @Transactional
    public MembershipStatusDto create(CreateMembershipStatusDto dto, UUID churchId) {
        if (repository.existsByChurchIdAndCodeIgnoreCase(churchId, dto.code())) {
            throw new MembershipStatusCodeAlreadyExistsException(dto.code());
        }

        boolean isDefault = Boolean.TRUE.equals(dto.isDefault());
        if (isDefault && repository.existsByChurchIdAndIsDefaultTrue(churchId)) {
            throw new MembershipStatusDefaultAlreadyExistsException();
        }

        MembershipStatus entity = mapper.toEntity(dto);
        entity.setChurchId(churchId);
        entity.setSortOrder(dto.sortOrder() != null ? dto.sortOrder() : 0);
        entity.setIsDefault(isDefault);
        entity.setActive(true);

        MembershipStatus saved = ConflictSafeSave.saveAndFlush(
                () -> repository.saveAndFlush(entity),
                dto,
                conflictResolvers,
                new MembershipStatusConflictException());

        log.info("Created MembershipStatus: id={}, code={}, church={}", saved.getId(), saved.getCode(), churchId);

        return mapper.toDto(saved);
    }
}
