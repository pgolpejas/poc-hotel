package com.hotel.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import com.hotel.core.domain.ddd.DomainError;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the Hotel aggregate invariants (pure domain, no spring).
 * Mutation-test friendly: each test kills boundary mutants of the validations.
 */
class HotelTest {

  private static final UUID ID = UUID.fromString("d1a97f69-7fa0-4301-b498-128d78860828");

  private static Hotel.HotelBuilder validHotel() {
    return Hotel.builder()
        .id(ID)
        .version(0)
        .name("Hotel California")
        .address("101 Madison Street")
        .city("California City")
        .state("CA")
        .country("USA")
        .postalCode("90210");
  }

  private static String repeat(final char c, final int len) {
    return String.valueOf(c).repeat(len);
  }

  @Test
  @DisplayName("when create with valid data then aggregate is created and event registered")
  void when_create_expect_aggregate_and_event() {
    final Hotel hotel = Hotel.create(validHotel().build());

    assertThat(hotel.id()).isEqualTo(ID);
    assertThat(hotel.name()).isEqualTo("Hotel California");
    assertThat(hotel.domainEvents()).hasSize(1);
  }

  @Test
  @DisplayName("when name exceeds 100 chars then domain error")
  void when_name_too_long_expect_domain_error() {
    assertThatThrownBy(() -> validHotel().name(repeat('n', 101)).build())
        .isInstanceOf(Exception.class)
        .hasMessageContaining("name");
  }

  @Test
  @DisplayName("when name exactly 100 chars then no error")
  void when_name_exactly_max_expect_no_error() {
    final Hotel hotel = Hotel.create(validHotel().name(repeat('n', 100)).build());
    assertThat(hotel.name()).hasSize(100);
  }

  @Test
  @DisplayName("when address exceeds 200 chars then domain error")
  void when_address_too_long_expect_error() {
    assertThatThrownBy(() -> validHotel().address(repeat('a', 201)).build()).isInstanceOf(Exception.class);
  }

  @Test
  @DisplayName("when city exceeds 100 chars then domain error")
  void when_city_too_long_expect_error() {
    assertThatThrownBy(() -> validHotel().city(repeat('c', 101)).build()).isInstanceOf(Exception.class);
  }

  @Test
  @DisplayName("when state exceeds 100 chars then domain error")
  void when_state_too_long_expect_error() {
    assertThatThrownBy(() -> validHotel().state(repeat('s', 101)).build()).isInstanceOf(Exception.class);
  }

  @Test
  @DisplayName("when country exceeds 100 chars then domain error")
  void when_country_too_long_expect_error() {
    assertThatThrownBy(() -> validHotel().country(repeat('u', 101)).build()).isInstanceOf(Exception.class);
  }

  @Test
  @DisplayName("when postalCode exceeds 10 chars then domain error")
  void when_postal_code_too_long_expect_error() {
    assertThatThrownBy(() -> validHotel().postalCode(repeat('p', 11)).build()).isInstanceOf(Exception.class);
  }

  @Test
  @DisplayName("when postalCode exactly 10 chars then no error")
  void when_postal_code_exactly_max_expect_ok() {
    final Hotel hotel = Hotel.create(validHotel().postalCode(repeat('p', 10)).build());
    assertThat(hotel.postalCode()).hasSize(10);
  }

  @Test
  @DisplayName("when update with valid data then fields updated and event registered")
  void when_update_expect_fields_updated() {
    final Hotel hotel = Hotel.create(validHotel().build());
    hotel.update(validHotel().name("Updated Name").build());

    assertThat(hotel.name()).isEqualTo("Updated Name");
    assertThat(hotel.domainEvents()).hasSize(2);
  }

  @Test
  @DisplayName("when delete then event registered")
  void when_delete_expect_event_registered() {
    final Hotel hotel = Hotel.create(validHotel().build());
    final int eventsBefore = hotel.domainEvents().size();
    hotel.delete();
    assertThat(hotel.domainEvents()).hasSize(eventsBefore + 1);
  }

  @Test
  @DisplayName("when id null then HotelId rejects")
  void when_id_null_expect_error() {
    assertThatThrownBy(() -> new HotelId(null))
        .isInstanceOf(Exception.class)
        .hasMessageContaining("HotelId");
  }
}
