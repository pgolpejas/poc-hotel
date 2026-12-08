package com.masters.infrastructure.repository;

import com.masters.infrastructure.entity.AdministrativeDivisionEntity;
import java.util.UUID;
import org.springframework.data.repository.CrudRepository;

public interface AdministrativeDivisionRepository
    extends CrudRepository<AdministrativeDivisionEntity, UUID> {

  boolean existsByCountryIdAndCode(String countryId, String code);

  boolean existsByCountryIdAndCodeAndIdNot(String countryId, String code, UUID id);
}
