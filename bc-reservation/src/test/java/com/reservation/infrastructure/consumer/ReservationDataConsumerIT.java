package com.reservation.infrastructure.consumer;

import static com.hotel.core.domain.utils.EventHelper.EVENT_TYPE;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.hotel.core.domain.dto.PaginationResponse;
import com.reservation.domain.dto.AggregatedReservationCriteria;
import com.reservation.domain.model.AggregatedReservation;
import com.reservation.domain.model.Room;
import com.reservation.domain.repository.AggregatedReservationRepository;
import com.reservation.domain.repository.RoomRepository;
import com.reservation.event.v1.ReservationEvent;
import com.reservation.event.v1.ReservationState;
import com.reservation.infrastructure.repository.entity.HotelEntity;
import com.reservation.infrastructure.repository.redis.HotelRedisRepository;
import com.reservation.utils.BaseITTest;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.test.context.jdbc.Sql;

class ReservationDataConsumerIT extends BaseITTest {

  @Autowired
  @Qualifier("handleReservation")
  private Consumer<Message<ReservationEvent>> handleReservation;

  @Autowired
  private HotelRedisRepository hotelRedisRepository;

  @Autowired
  private RoomRepository roomRepository;

  @Autowired
  private AggregatedReservationRepository aggregatedReservationRepository;

  private static final UUID HOTEL_ID = UUID.fromString("d1a97f69-7fa0-4301-b498-128d78860828");

  private static final UUID RESERVATION_ID = UUID.fromString("d1a97f69-7fa0-4301-b498-128d78860828");

  @Test
  void when_not_reservation_by_hotel_id_then_add_aggregated_reservation() {

    this.cleanRedis();

    final ReservationEvent reservationEvent = createReservationEvent();

    final Message<ReservationEvent> message = createReservationEventMessage(reservationEvent);

    this.handleReservation.accept(message);
    this.handleReservation.accept(message);

    final PaginationResponse<AggregatedReservation> paginationResponse =
        this.getAggregatedReservationPaginationResponse();
    assertThat(paginationResponse).isNotNull();
    assertThat(paginationResponse.data()).hasSize(1);
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().rooms()).isEmpty();
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().id()).isEqualTo(HOTEL_ID);
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().name()).isNull();
    assertThat(paginationResponse.data().getFirst().getReservation().start()).isEqualTo(LocalDate.now());
    assertThat(paginationResponse.data().getFirst().getReservation().end()).isEqualTo(LocalDate.now().plusDays(1));
    assertThat(paginationResponse.data().getFirst().getReservation().status()).isEqualTo("ON");
    assertThat(paginationResponse.data().getFirst().getReservation().roomTypeId()).isEqualTo(2);
    assertThat(paginationResponse.data().getFirst().getReservation().guestId())
        .isEqualTo(UUID.fromString(reservationEvent.getState().getGuestId().toString()));
  }

  @Test
  void when_hotel_created_and_not_reservation_by_hotel_id_then_add_aggregated_reservation() {

    this.cleanRedis();

    this.addHotelToRedis();

    final ReservationEvent reservationEvent = createReservationEvent();

    final Message<ReservationEvent> message = createReservationEventMessage(reservationEvent);

    this.handleReservation.accept(message);

    final PaginationResponse<AggregatedReservation> paginationResponse =
        this.getAggregatedReservationPaginationResponse();
    assertThat(paginationResponse).isNotNull();
    assertThat(paginationResponse.data()).hasSize(1);
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().rooms()).isEmpty();
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().id()).isEqualTo(HOTEL_ID);
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().name()).isEqualTo("Hotel");
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().state()).isNull();
    assertThat(paginationResponse.data().getFirst().getReservation().start()).isEqualTo(LocalDate.now());
    assertThat(paginationResponse.data().getFirst().getReservation().end()).isEqualTo(LocalDate.now().plusDays(1));
    assertThat(paginationResponse.data().getFirst().getReservation().status()).isEqualTo("ON");
    assertThat(paginationResponse.data().getFirst().getReservation().roomTypeId()).isEqualTo(2);
    assertThat(paginationResponse.data().getFirst().getReservation().guestId())
        .isEqualTo(UUID.fromString(reservationEvent.getState().getGuestId().toString()));
  }

  @Test
  void when_hotel_created_with_rooms_and_not_reservation_by_hotel_id_then_add_aggregated_reservation() {

    this.cleanRedis();

    this.hotelRedisRepository.save(HotelEntity.builder()
        .id(HOTEL_ID)
        .name("Hotel")
        .build());
    this.roomRepository.save(Room.builder().id(UUID.randomUUID()).roomTypeId(2).roomNumber("101").build(), HOTEL_ID);

    final ReservationEvent reservationEvent = createReservationEvent();

    final Message<ReservationEvent> message = createReservationEventMessage(reservationEvent);

    this.handleReservation.accept(message);

    final PaginationResponse<AggregatedReservation> paginationResponse =
        this.getAggregatedReservationPaginationResponse();
    assertThat(paginationResponse).isNotNull();
    assertThat(paginationResponse.data()).hasSize(1);
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().rooms()).hasSize(1);
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().id()).isEqualTo(HOTEL_ID);
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().name()).isEqualTo("Hotel");
    assertThat(paginationResponse.data().getFirst().getReservation().start()).isEqualTo(LocalDate.now());
    assertThat(paginationResponse.data().getFirst().getReservation().end()).isEqualTo(LocalDate.now().plusDays(1));
    assertThat(paginationResponse.data().getFirst().getReservation().status()).isEqualTo("ON");
    assertThat(paginationResponse.data().getFirst().getReservation().roomTypeId()).isEqualTo(2);
    assertThat(paginationResponse.data().getFirst().getReservation().guestId())
        .isEqualTo(UUID.fromString(reservationEvent.getState().getGuestId().toString()));
  }

  @Test
  @Sql({"/sql/aggregated-reservation/single_without_hotel_data.sql"})
  void when_hotel_created_with_rooms_and_reservation_by_hotel_id_then_add_hotel_to_redis_and_update_reservation() {

    this.cleanRedis();

    this.hotelRedisRepository.save(HotelEntity.builder()
        .id(HOTEL_ID)
        .name("Hotel")
        .build());
    this.roomRepository.save(Room.builder().id(UUID.randomUUID()).roomTypeId(2).roomNumber("101").build(), HOTEL_ID);

    final ReservationEvent reservationEvent = createReservationEvent();

    final Message<ReservationEvent> message = createReservationEventMessage(reservationEvent);

    this.handleReservation.accept(message);

    final PaginationResponse<AggregatedReservation> paginationResponse =
        this.getAggregatedReservationPaginationResponse();
    assertThat(paginationResponse).isNotNull();
    assertThat(paginationResponse.data()).hasSize(1);
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().rooms()).hasSize(1);
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().id()).isEqualTo(HOTEL_ID);
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().name()).isEqualTo("Hotel");
    assertThat(paginationResponse.data().getFirst().getReservation().hotel().city()).isNull();
    assertThat(paginationResponse.data().getFirst().getReservation().start()).isEqualTo(LocalDate.now());
    assertThat(paginationResponse.data().getFirst().getReservation().end()).isEqualTo(LocalDate.now().plusDays(1));
    assertThat(paginationResponse.data().getFirst().getReservation().status()).isEqualTo("ON");
    assertThat(paginationResponse.data().getFirst().getReservation().roomTypeId()).isEqualTo(2);
    assertThat(paginationResponse.data().getFirst().getReservation().guestId())
        .isEqualTo(UUID.fromString(reservationEvent.getState().getGuestId().toString()));
  }

  @Test
  void when_reservation_deleted_then_remove_aggregated_reservation() {
    this.cleanRedis();
    final ReservationEvent reservationEvent = createReservationEvent();
    this.handleReservation.accept(createReservationEventMessage(reservationEvent));

    final ReservationEvent deletedEvent = ReservationEvent.newBuilder()
        .setEventId(UUID.randomUUID().toString())
        .setEventType("ReservationDeleted")
        .setAggregateId(RESERVATION_ID.toString())
        .setOccurredOn(Instant.now())
        .setTriggeredBy("integration-test")
        .setVersion(1)
        .setState(null)
        .build();
    this.handleReservation.accept(createReservationEventMessage(deletedEvent));

    assertThat(this.aggregatedReservationRepository.findById(RESERVATION_ID)).isEmpty();
    assertThat(this.aggregatedReservationRepository.searchByMongo(AggregatedReservationCriteria.builder()
        .hotelIds(Set.of(HOTEL_ID))
        .page(0)
        .limit(-1)
        .sortDirection("ASC")
        .sortBy("start_date")
        .build()).data()).isEmpty();
  }

  @Test
  void when_reservation_status_is_null_then_project_null_status() {
    this.cleanRedis();
    final ReservationEvent reservationEvent = createReservationEvent(null);

    this.handleReservation.accept(createReservationEventMessage(reservationEvent));

    assertThat(this.getAggregatedReservationPaginationResponse().data()).singleElement()
        .extracting(reservation -> reservation.getReservation().status())
        .isNull();
  }

  private void cleanRedis() {
    this.hotelRedisRepository.deleteAll();
    this.roomRepository.deleteByHotelId(HOTEL_ID);
    assertThat(this.hotelRedisRepository.findAll()).isEmpty();
  }

  private static ReservationEvent createReservationEvent() {
    return createReservationEvent("ON");
  }

  private static ReservationEvent createReservationEvent(final String status) {
    return ReservationEvent.newBuilder()
        .setEventId(UUID.randomUUID().toString())
        .setEventType("ReservationCreated")
        .setAggregateId(RESERVATION_ID.toString())
        .setOccurredOn(Instant.now())
        .setTriggeredBy("integration-test")
        .setVersion(0)
        .setState(ReservationState.newBuilder()
            .setId(RESERVATION_ID.toString())
            .setHotelId(HOTEL_ID.toString())
            .setRoomTypeId(2)
            .setGuestId(UUID.randomUUID().toString())
            .setStart(LocalDate.now().toString())
            .setEnd(LocalDate.now().plusDays(1).toString())
            .setStatus(status)
            .build())
        .build();
  }

  private void addHotelToRedis() {
    this.hotelRedisRepository.save(HotelEntity.builder()
        .id(HOTEL_ID)
        .name("Hotel")
        .city("City")
        .build());
  }

  private PaginationResponse<AggregatedReservation> getAggregatedReservationPaginationResponse() {
    return this.aggregatedReservationRepository.searchBySelection(AggregatedReservationCriteria.builder()
        .hotelIds(Set.of(HOTEL_ID))
        .page(0)
        .limit(-1)
        .sortDirection("ASC")
        .sortBy("start_date")
        .build());
  }

  private static @NotNull Message<ReservationEvent> createReservationEventMessage(ReservationEvent reservationEvent) {
    final Map<String, Object> headers = new HashMap<>();
    headers.put(EVENT_TYPE, reservationEvent.getEventType().toString());
    return MessageBuilder.withPayload(reservationEvent)
        .copyHeaders(headers)
        .build();
  }
}
