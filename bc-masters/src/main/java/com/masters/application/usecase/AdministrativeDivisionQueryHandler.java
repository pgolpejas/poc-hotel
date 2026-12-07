package com.masters.application.usecase;

import com.masters.domain.error.MasterDataNotFoundException;
import com.masters.domain.model.AdministrativeDivision;
import com.masters.domain.model.AdministrativeDivisionId;
import com.masters.domain.query.AdministrativeDivisionFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import com.masters.domain.repository.AdministrativeDivisionStore;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AdministrativeDivisionQueryHandler {

  private final AdministrativeDivisionStore divisionStore;

  public AdministrativeDivision getById(final UUID id) {
    final AdministrativeDivisionId divisionId = new AdministrativeDivisionId(id);
    return this.divisionStore.findById(divisionId)
        .orElseThrow(() -> new MasterDataNotFoundException("Administrative division", id.toString()));
  }

  public PageResult<AdministrativeDivision> findPage(
      final AdministrativeDivisionFilter filter, final PageCriteria page) {
    return this.divisionStore.findPage(filter, page);
  }
}
