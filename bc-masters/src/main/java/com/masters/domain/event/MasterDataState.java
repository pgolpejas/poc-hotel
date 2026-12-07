package com.masters.domain.event;

import java.io.Serializable;
import java.util.UUID;

public sealed interface MasterDataState extends Serializable
    permits MasterDataState.CountryState, MasterDataState.AdministrativeDivisionState,
    MasterDataState.MunicipalityState {

  record CountryState(String isoAlpha2, String isoAlpha3, String name, boolean active)
      implements MasterDataState {
  }

  record AdministrativeDivisionState(UUID id, String countryId, String code, String name,
      int divisionLevel, boolean active) implements MasterDataState {
  }

  record MunicipalityState(UUID id, UUID administrativeDivisionId, String code, String name,
      boolean active) implements MasterDataState {
  }
}
