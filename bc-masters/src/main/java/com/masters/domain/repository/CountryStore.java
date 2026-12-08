package com.masters.domain.repository;

import com.masters.domain.model.Country;
import com.masters.domain.model.CountryId;
import com.masters.domain.query.CountryFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import java.util.Optional;

public interface CountryStore {

  Optional<Country> findById(CountryId id);

  PageResult<Country> findPage(CountryFilter filter, PageCriteria page);

  boolean existsByIsoAlpha3(String isoAlpha3);

  boolean existsByIsoAlpha3AndIdNot(String isoAlpha3, CountryId id);

  Country save(Country country);

  void delete(CountryId id);
}
