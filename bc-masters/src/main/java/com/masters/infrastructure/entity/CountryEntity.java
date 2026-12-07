package com.masters.infrastructure.entity;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("country")
public record CountryEntity(
    @Id @Column("iso_alpha2") String isoAlpha2,
    @Column("iso_alpha3") String isoAlpha3,
    String name,
    boolean active,
    @Version Integer version) {
}
