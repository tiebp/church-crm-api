package org.churchcrm.churchcrmapi.membership.internal.families;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Family.
 * Internal to the module.
 */
@Repository
public interface FamilyRepository extends JpaRepository<Family, UUID>, JpaSpecificationExecutor<Family> {

    boolean existsByChurchIdAndNameIgnoreCase(UUID churchId, String name);

    Optional<Family> findByChurchIdAndId(UUID churchId, UUID id);

    @EntityGraph(attributePaths = {"people", "people.membershipStatus"})
//    @Query("""
//            select distinct f
//            from Family f
//            where f.churchId = :churchId and f.id = :id
//            """)
    Optional<Family> findWithRosterByChurchIdAndId(
            @Param("churchId") UUID churchId,
            @Param("id") UUID id);

    List<Family> findByChurchIdAndIdIn(UUID churchId, Collection<UUID> ids);
}
