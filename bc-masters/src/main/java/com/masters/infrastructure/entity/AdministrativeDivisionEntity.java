package com.masters.infrastructure.entity;

import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("administrative_division")
public record AdministrativeDivisionEntity(
    @Id UUID id,
    @Column("country_id") String countryId,
    String code,
    String name,
    @Column("division_level") int divisionLevel,
    boolean active,
    @Version Integer version) {
}
