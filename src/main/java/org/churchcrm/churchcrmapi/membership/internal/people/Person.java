package org.churchcrm.churchcrmapi.membership.internal.people;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinColumns;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import org.churchcrm.churchcrmapi.crosscutting.auditing.Audit;
import org.churchcrm.churchcrmapi.membership.internal.families.Family;
import org.churchcrm.churchcrmapi.membership.internal.roles.FamilyRole;
import org.churchcrm.churchcrmapi.membership.internal.statuses.MembershipStatus;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Church-scoped person belonging to an existing family.
 *
 * ArchUnit Rules:
 * - Rule #1: Has @Embedded Audit field
 * - Rule #2: Uses UUID for @Id
 * - Rule #4: No inheritance (extends nothing)
 * - Rule #5: Audit field named "audit"
 * - Rule #6: Has @EntityListeners(AuditingEntityListener.class)
 */
@Entity
@Table(schema = "membership", name = "people")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString(exclude = {"family", "membershipStatus", "familyRoleConfig"})
public class Person {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "church_id", nullable = false)
    private UUID churchId;

    @Column(name = "family_id", nullable = false)
    private UUID familyId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "family_id", insertable = false, updatable = false)
    private Family family;

    @Embedded
    private PersonName name;

    @Column(name = "family_role", nullable = false, length = 50)
    private String familyRole;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "church_id", referencedColumnName = "church_id",
                    insertable = false, updatable = false),
            @JoinColumn(name = "family_role", referencedColumnName = "code",
                    insertable = false, updatable = false)
    })
    private FamilyRole familyRoleConfig;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Embedded
    private PersonContactInfo contactInfo;

    @Embedded
    private PersonMembershipInfo membershipInfo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumns({
            @JoinColumn(name = "church_id", referencedColumnName = "church_id",
                    insertable = false, updatable = false),
            @JoinColumn(name = "status_code", referencedColumnName = "code",
                    insertable = false, updatable = false)
    })
    private MembershipStatus membershipStatus;

    @Embedded
    private Audit audit = new Audit();
}
