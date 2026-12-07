package com.masters.infrastructure.entity;

import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("municipality")
public record MunicipalityEntity(
    @Id UUID id,
    @Column("administrative_division_id") UUID administrativeDivisionId,
    String code,
    String name,
    boolean active,
    @Version Integer version) {
}
