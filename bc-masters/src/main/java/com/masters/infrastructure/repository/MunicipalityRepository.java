package com.masters.infrastructure.repository;

import com.masters.infrastructure.entity.MunicipalityEntity;
import java.util.UUID;
import org.springframework.data.repository.CrudRepository;

public interface MunicipalityRepository extends CrudRepository<MunicipalityEntity, UUID> {

  boolean existsByAdministrativeDivisionIdAndCode(UUID administrativeDivisionId, String code);

  boolean existsByAdministrativeDivisionIdAndCodeAndIdNot(UUID administrativeDivisionId, String code, UUID id);
}
