package com.reservation.application.usecase;

import java.sql.PreparedStatement;
import java.util.Set;
import java.util.UUID;

import com.hotel.core.domain.dto.PaginationResponse;
import com.reservation.domain.dto.AggregatedReservationCriteria;
import com.reservation.domain.model.AggregatedReservation;
import com.reservation.domain.model.Hotel;
import com.reservation.domain.repository.AggregatedReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class HotelReservationProjectionUpdater {

  private final JdbcTemplate jdbcTemplate;

  private final AggregatedReservationRepository aggregatedReservationRepository;

  @Transactional
  public void withHotelLock(final UUID hotelId, final Runnable operation) {
    this.jdbcTemplate.execute((ConnectionCallback<Void>) connection -> {
      try (PreparedStatement statement =
          connection.prepareStatement("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))")) {
        statement.setString(1, hotelId.toString());
        statement.execute();
      }
      return null;
    });
    operation.run();
  }

  public void refreshReservations(final Hotel hotel) {
    final PaginationResponse<AggregatedReservation> reservations =
        this.aggregatedReservationRepository.searchBySelection(AggregatedReservationCriteria.builder()
            .hotelIds(Set.of(hotel.id()))
            .page(0)
            .limit(-1)
            .sortDirection("ASC")
            .sortBy("start_date")
            .build());
    reservations.data().forEach(reservation -> {
      reservation.updateHotel(hotel);
      this.aggregatedReservationRepository.update(reservation);
    });
  }
}
