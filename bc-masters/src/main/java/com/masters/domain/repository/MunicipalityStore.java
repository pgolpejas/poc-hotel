package com.masters.domain.repository;

import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.model.Municipality;
import com.masters.domain.model.MunicipalityId;
import com.masters.domain.query.MunicipalityFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import java.util.Optional;

public interface MunicipalityStore {

  Optional<Municipality> findById(MunicipalityId id);

  PageResult<Municipality> findPage(MunicipalityFilter filter, PageCriteria page);

  boolean existsByAdministrativeDivisionIdAndCode(AdministrativeDivisionId divisionId, String code);

  boolean existsByAdministrativeDivisionIdAndCodeAndIdNot(
      AdministrativeDivisionId divisionId, String code, MunicipalityId id);

  Municipality save(Municipality municipality);

  void delete(MunicipalityId id);
}
