package org.churchcrm.churchcrmapi.organization.internal.congregation;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for church-scoped congregations.
 */
@Repository
public interface CongregationRepository extends JpaRepository<Congregation, UUID> {

    Optional<Congregation> findByChurchIdAndId(UUID churchId, UUID id);

    Optional<Congregation> findByChurchIdAndIsMainTrue(UUID churchId);

    List<Congregation> findByChurchIdOrderByIsMainDescNameAscIdAsc(UUID churchId);
}
