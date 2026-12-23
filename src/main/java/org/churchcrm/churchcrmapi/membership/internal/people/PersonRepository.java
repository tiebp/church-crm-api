package org.churchcrm.churchcrmapi.membership.internal.people;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository for Person.
 * Internal to the module.
 */
@Repository
public interface PersonRepository extends JpaRepository<Person, UUID>, JpaSpecificationExecutor<Person> {

    @Override
    @EntityGraph(attributePaths = {"family", "membershipStatus", "familyRoleConfig"})
    Page<Person> findAll(Specification<Person> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"family", "membershipStatus", "familyRoleConfig"})
    Optional<Person> findByChurchIdAndId(UUID churchId, UUID id);

    List<Person> findByChurchIdAndFamilyId(UUID churchId, UUID familyId);

    @EntityGraph(attributePaths = {"family", "membershipStatus", "familyRoleConfig"})
    List<Person> findByChurchIdAndFamilyId(UUID churchId, UUID familyId, Sort sort);

    long countByChurchIdAndFamilyId(UUID churchId, UUID familyId);

    List<Person> findByChurchIdAndMembershipInfoStatusCode(UUID churchId, String statusCode);
}
