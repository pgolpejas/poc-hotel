package com.masters.domain.repository;

import com.masters.domain.model.AdministrativeDivision;
import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.model.CountryId;
import com.masters.domain.query.AdministrativeDivisionFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import java.util.Optional;

public interface AdministrativeDivisionStore {

  Optional<AdministrativeDivision> findById(AdministrativeDivisionId id);

  PageResult<AdministrativeDivision> findPage(AdministrativeDivisionFilter filter, PageCriteria page);

  boolean existsByCountryIdAndCode(CountryId countryId, String code);

  boolean existsByCountryIdAndCodeAndIdNot(CountryId countryId, String code, AdministrativeDivisionId id);

  AdministrativeDivision save(AdministrativeDivision division);

  void delete(AdministrativeDivisionId id);
}
