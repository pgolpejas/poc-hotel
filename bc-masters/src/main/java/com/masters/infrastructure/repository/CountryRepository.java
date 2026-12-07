package com.masters.infrastructure.repository;

import com.masters.infrastructure.entity.CountryEntity;
import org.springframework.data.repository.CrudRepository;

public interface CountryRepository extends CrudRepository<CountryEntity, String> {

  boolean existsByIsoAlpha3(String isoAlpha3);

  boolean existsByIsoAlpha3AndIsoAlpha2Not(String isoAlpha3, String isoAlpha2);
}
