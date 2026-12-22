package org.churchcrm.churchcrmapi.membership.internal.people;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/**
 * Embedded membership information value object for a person.
 * The status label is resolved for responses and is not persisted.
 */
@Embeddable
@Getter
@Setter
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class PersonMembershipInfo {

    @Column(name = "status_code", length = 50, nullable = false)
    private String statusCode;

    @Column(name = "baptism_date")
    private LocalDate baptismDate;

    @Column(name = "membership_date")
    private LocalDate membershipDate;

    @Column(name = "friend_date")
    private LocalDate friendDate;
}
