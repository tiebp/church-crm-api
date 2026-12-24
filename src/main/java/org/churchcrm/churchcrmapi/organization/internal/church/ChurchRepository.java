package org.churchcrm.churchcrmapi.organization.internal.church;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface ChurchRepository extends JpaRepository<Church, UUID> {

    boolean existsByHostName(String hostName);
}
