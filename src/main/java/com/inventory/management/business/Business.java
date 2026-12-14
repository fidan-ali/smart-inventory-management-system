package com.inventory.management.business;

import com.inventory.management.common.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "business")
@NoArgsConstructor
public class Business extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(name = "created_by", nullable = false, updatable = false)
    private Long createdBy;

    /** IANA time zone used to decide where a reporting day starts and ends. */
    @Column(name = "time_zone", nullable = false)
    private String timeZone;

    public Business(String name, String description, Long createdBy, String timeZone) {
        this.name = name;
        this.description = description;
        this.createdBy = createdBy;
        this.timeZone = timeZone;
    }

    public java.time.ZoneId zoneId() {
        return java.time.ZoneId.of(timeZone);
    }
}
