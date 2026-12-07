package com.masters.infrastructure.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.masters.domain.error.InvalidMasterDataException;
import com.masters.domain.error.MasterDataConflictException;
import com.masters.domain.error.MasterDataNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

class MasterDataExceptionHandlerTest {

  private final MasterDataExceptionHandler handler = new MasterDataExceptionHandler();

  @Test
  void mapsInvalidAndMissingResourcesToTheirHttpStatuses() {
    final ProblemDetail invalid = this.handler.handleInvalidMasterData(
        new InvalidMasterDataException("invalid value"));
    final ProblemDetail missing = this.handler.handleNotFound(
        new MasterDataNotFoundException("Country", "ES"));

    assertThat(invalid.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    assertThat(invalid.getDetail()).isEqualTo("invalid value");
    assertThat(missing.getStatus()).isEqualTo(HttpStatus.NOT_FOUND.value());
    assertThat(missing.getDetail()).isEqualTo("Country not found: ES");
  }

  @Test
  void mapsAllConflictsAndHidesPersistenceDetails() {
    final ProblemDetail domainConflict =
        this.handler.handleConflict(new MasterDataConflictException("duplicate code"));
    final ProblemDetail integrityConflict =
        this.handler.handleConflict(new DataIntegrityViolationException("database detail"));
    final ProblemDetail staleUpdate =
        this.handler.handleConflict(new OptimisticLockingFailureException("stale version"));

    assertThat(domainConflict.getStatus()).isEqualTo(HttpStatus.CONFLICT.value());
    assertThat(domainConflict.getDetail()).isEqualTo("duplicate code");
    assertThat(integrityConflict.getDetail())
        .isEqualTo("The master data change conflicts with existing data.");
    assertThat(staleUpdate.getDetail())
        .isEqualTo("The master data change conflicts with existing data.");
  }
}
