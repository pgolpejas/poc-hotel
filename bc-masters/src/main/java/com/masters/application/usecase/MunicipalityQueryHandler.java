package com.masters.application.usecase;

import com.masters.domain.error.MasterDataNotFoundException;
import com.masters.domain.model.Municipality;
import com.masters.domain.model.MunicipalityId;
import com.masters.domain.query.MunicipalityFilter;
import com.masters.domain.query.PageCriteria;
import com.masters.domain.query.PageResult;
import com.masters.domain.repository.MunicipalityStore;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MunicipalityQueryHandler {

  private final MunicipalityStore municipalityStore;

  public Municipality getById(final UUID id) {
    final MunicipalityId municipalityId = new MunicipalityId(id);
    return this.municipalityStore.findById(municipalityId)
        .orElseThrow(() -> new MasterDataNotFoundException("Municipality", id.toString()));
  }

  public PageResult<Municipality> findPage(final MunicipalityFilter filter, final PageCriteria page) {
    return this.municipalityStore.findPage(filter, page);
  }
}
