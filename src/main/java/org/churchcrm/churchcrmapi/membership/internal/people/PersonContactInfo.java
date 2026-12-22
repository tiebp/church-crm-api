package org.churchcrm.churchcrmapi.membership.internal.people;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.util.Map;

/**
 * Embedded contact information value object for a person.
 * All fields are optional; validation happens on the request DTO.
 */
@Embeddable
@Getter
@Setter
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class PersonContactInfo {

    @Column(name = "cell_phone", length = 20)
    private String cellPhone;

    @Column(name = "home_phone", length = 20)
    private String homePhone;

    @Column(name = "work_phone", length = 20)
    private String workPhone;

    @Column(length = 254)
    private String email;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "social_networks", columnDefinition = "jsonb")
    private Map<String, String> socialNetworks;
}
