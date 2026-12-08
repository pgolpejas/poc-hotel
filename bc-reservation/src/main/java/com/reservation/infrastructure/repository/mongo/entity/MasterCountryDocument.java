package com.reservation.infrastructure.repository.mongo.entity;

import java.util.Set;

import lombok.Builder;
import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@Builder
@Document(collection = "master_country_projection")
@CompoundIndex(name = "active_country_aliases", def = "{'active': 1, 'lookupAliases': 1}")
public class MasterCountryDocument {

  @Id
  private String id;

  private String isoAlpha3;

  private String name;

  private boolean active;

  private int version;

  private Set<String> lookupAliases;
}
