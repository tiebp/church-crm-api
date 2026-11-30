package org.churchcrm.churchcrmapi.membership.internal;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

/**
 * Repository for Person.
 * Internal to the module.
 */
@Repository
interface PersonRepository extends JpaRepository<Person, UUID> {

    List<Person> findByChurchIdAndFamilyId(UUID churchId, UUID familyId);

    long countByChurchIdAndFamilyId(UUID churchId, UUID familyId);

    List<Person> findByChurchIdAndMembershipInfoStatusCode(UUID churchId, String statusCode);
}
