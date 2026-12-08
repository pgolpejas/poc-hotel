package com.hotel.domain.event;

public record HotelState(
    String id,
    String name,
    String address,
    String city,
    String state,
    String country,
    String postalCode) {
}
