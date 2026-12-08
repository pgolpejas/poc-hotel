package com.masters.application.usecase;

import com.masters.domain.error.MasterDataNotFoundException;
import com.masters.domain.model.Country;
import com.masters.domain.model.CountryId;
import com.masters.domain.query.CountryFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import com.masters.domain.repository.CountryStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CountryQueryHandler {

  private final CountryStore countryStore;

  public Country getById(final String id) {
    final CountryId countryId = new CountryId(id);
    return this.countryStore.findById(countryId)
        .orElseThrow(() -> new MasterDataNotFoundException("Country", id));
  }

  public PageResult<Country> findPage(final CountryFilter filter, final PageCriteria page) {
    return this.countryStore.findPage(filter, page);
  }
}
