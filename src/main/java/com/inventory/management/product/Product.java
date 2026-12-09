package com.inventory.management.product;

import com.inventory.management.common.entity.AuditableEntity;
import com.inventory.management.common.unit.MeasurementUnit;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "product")
@NoArgsConstructor
public class Product extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "business_id", nullable = false, updatable = false)
    private Long businessId;

    @Column(nullable = false)
    private String name;

    private String description;

    private String category;

    @Enumerated(EnumType.STRING)
    @Column(name = "base_unit", nullable = false)
    private MeasurementUnit baseUnit;

    public Product(Long businessId, String name, String description, String category, MeasurementUnit baseUnit) {
        this.businessId = businessId;
        this.name = name;
        this.description = description;
        this.category = category;
        this.baseUnit = baseUnit;
    }
}
