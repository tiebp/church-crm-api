package org.churchcrm.churchcrmapi.membership.internal.roles;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for FamilyRole.
 * Internal to the module.
 */
@Repository
public interface FamilyRoleRepository extends JpaRepository<FamilyRole, UUID> {

    List<FamilyRole> findByChurchIdOrderBySortOrderAsc(UUID churchId);

    Optional<FamilyRole> findByChurchIdAndId(UUID churchId, UUID id);

    boolean existsByChurchIdAndCodeIgnoreCase(UUID churchId, String code);

    Optional<FamilyRole> findByChurchIdAndCodeAndActiveTrue(UUID churchId, String code);

    /**
     * Inserts the four default family roles for a church in a single statement.
     * ON CONFLICT DO NOTHING makes duplicate event deliveries and retries safe.
     *
     * @return the number of rows inserted
     */
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            INSERT INTO membership.family_roles
                (id, church_id, code, label, sort_order, active,
                 created_at, updated_at, created_by, updated_by)
            VALUES
                (gen_random_uuid(), :churchId, 'husband', 'Husband', 0, true,
                 CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'system', 'system'),
                (gen_random_uuid(), :churchId, 'wife', 'Wife', 1, true,
                 CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'system', 'system'),
                (gen_random_uuid(), :churchId, 'child', 'Child', 2, true,
                 CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'system', 'system'),
                (gen_random_uuid(), :churchId, 'other', 'Other', 3, true,
                 CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'system', 'system')
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    int seedDefaults(@Param("churchId") UUID churchId);
}
