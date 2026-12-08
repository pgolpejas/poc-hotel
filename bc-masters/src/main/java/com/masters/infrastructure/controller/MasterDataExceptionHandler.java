package com.masters.infrastructure.controller;

import com.masters.domain.error.InvalidMasterDataException;
import com.masters.domain.error.MasterDataConflictException;
import com.masters.domain.error.MasterDataNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class MasterDataExceptionHandler {

  @ExceptionHandler(InvalidMasterDataException.class)
  ProblemDetail handleInvalidMasterData(final InvalidMasterDataException exception) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, exception.getMessage());
  }

  @ExceptionHandler(MasterDataNotFoundException.class)
  ProblemDetail handleNotFound(final MasterDataNotFoundException exception) {
    return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, exception.getMessage());
  }

  @ExceptionHandler({MasterDataConflictException.class, DataIntegrityViolationException.class,
      OptimisticLockingFailureException.class})
  ProblemDetail handleConflict(final Exception exception) {
    final String detail = exception instanceof MasterDataConflictException
        ? exception.getMessage() : "The master data change conflicts with existing data.";
    return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, detail);
  }
}
