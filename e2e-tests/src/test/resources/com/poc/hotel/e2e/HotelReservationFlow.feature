Feature: Create a hotel and reserve one of its rooms across services

  Background:
    * def KafkaEventProbe = Java.type('com.poc.hotel.e2e.KafkaEventProbe')
    * def kafka = KafkaEventProbe.instance()
    * def UUID = Java.type('java.util.UUID')
    * def LocalDate = Java.type('java.time.LocalDate')
    * def hotelId = UUID.randomUUID().toString()
    * def roomId = UUID.randomUUID().toString()
    * def inventoryId = UUID.randomUUID().toString()
    * def reservationId = UUID.randomUUID().toString()
    * def guestId = UUID.randomUUID().toString()
    * def stayDate = LocalDate.now().plusDays(30).toString()

  Scenario: Create hotel, room and inventory, then reserve and verify Kafka events
    Given url 'http://localhost:19080'
    And path '/v1/hotel'
    And request
      """
      {
        id: '#(UUID.randomUUID().toString())',
        name: 'Invalid E2E Hotel',
        address: '1 E2E Street',
        city: 'Unknown',
        state: 'Madrid',
        country: 'ES',
        postalCode: '28001'
      }
      """
    When method post
    Then status 400

    Given url 'http://localhost:19080'
    And path '/v1/hotel'
    And request
      """
      {
        id: '#(hotelId)',
        name: 'E2E Hotel',
        address: '1 E2E Street',
        city: 'Madrid',
        state: 'Madrid',
        country: 'ES',
        postalCode: '28001'
      }
      """
    When method post
    Then status 201

    * def hotelEvent = kafka.awaitEvent('poc.hotel.v1', hotelId, 'HotelCreated')
    * match hotelEvent.key == hotelId
    * match hotelEvent.eventId == '#string'
    * match hotelEvent.eventType == 'HotelCreated'
    * match hotelEvent.aggregateId == hotelId
    * match hotelEvent.version == 0
    * match hotelEvent.occurredOn == '#number'
    * match hotelEvent.changes == []
    * match hotelEvent.state == { id: '#(hotelId)', name: 'E2E Hotel', address: '1 E2E Street', city: 'Madrid', state: 'Madrid', country: 'ES', postalCode: '28001' }
    * match hotelEvent.headers.event_id == hotelEvent.eventId
    * match hotelEvent.headers.event_type == 'HotelCreated'
    * match hotelEvent.headers.entity_type == 'Hotel'
    * match hotelEvent.headers.occurred_on == '#string'
    * match hotelEvent.headers.schema_version == '1'

    Given url 'http://localhost:19080'
    And path '/v1/hotel-room'
    And request
      """
      {
        id: '#(roomId)',
        hotelId: '#(hotelId)',
        roomTypeId: 1,
        name: 'E2E Room',
        floor: 2,
        roomNumber: '201',
        available: true
      }
      """
    When method post
    Then status 201

    * def roomEvent = kafka.awaitEvent('poc.room.v1', roomId, 'RoomCreated')
    * match roomEvent.key == roomId
    * match roomEvent.eventId == '#string'
    * match roomEvent.eventType == 'RoomCreated'
    * match roomEvent.aggregateId == roomId
    * match roomEvent.version == 0
    * match roomEvent.occurredOn == '#number'
    * match roomEvent.changes == []
    * match roomEvent.state == { id: '#(roomId)', roomTypeId: 1, hotelId: '#(hotelId)', name: 'E2E Room', floor: 2, roomNumber: '201', available: true }
    * match roomEvent.headers.event_id == roomEvent.eventId
    * match roomEvent.headers.event_type == 'RoomCreated'
    * match roomEvent.headers.entity_type == 'Room'
    * match roomEvent.headers.occurred_on == '#string'
    * match roomEvent.headers.schema_version == '1'

    Given url 'http://localhost:19081'
    And path '/v1/hotel-room-type-inventory'
    And request
      """
      {
        id: '#(inventoryId)',
        hotelId: '#(hotelId)',
        roomTypeId: 1,
        roomTypeInventoryDate: '#(stayDate)',
        totalInventory: 2,
        totalReserved: 0
      }
      """
    When method post
    Then status 201

    * def inventoryEvent = kafka.awaitEvent('poc.roomTypeInventory.v1', inventoryId, 'RoomTypeInventoryCreated')
    * match inventoryEvent.key == inventoryId
    * match inventoryEvent.eventId == '#string'
    * match inventoryEvent.eventType == 'RoomTypeInventoryCreated'
    * match inventoryEvent.aggregateId == inventoryId
    * match inventoryEvent.version == 0
    * match inventoryEvent.occurredOn == '#number'
    * match inventoryEvent.changes == []
    * match inventoryEvent.state == { id: '#(inventoryId)', hotelId: '#(hotelId)', roomTypeId: 1, date: '#(stayDate)', totalInventory: 2, totalReserved: 0 }
    * match inventoryEvent.headers.event_id == inventoryEvent.eventId
    * match inventoryEvent.headers.event_type == 'RoomTypeInventoryCreated'
    * match inventoryEvent.headers.entity_type == 'RoomTypeInventory'
    * match inventoryEvent.headers.occurred_on == '#string'
    * match inventoryEvent.headers.schema_version == '1'

    Given url 'http://localhost:19081'
    And path '/v1/hotel-reservation'
    And request
      """
      {
        id: '#(reservationId)',
        hotelId: '#(hotelId)',
        roomTypeId: 1,
        guestId: '#(guestId)',
        start: '#(stayDate)',
        end: '#(stayDate)',
        status: 'ON'
      }
      """
    When method post
    Then status 201

    * def reservationEvent = kafka.awaitEvent('poc.reservation.v1', reservationId, 'ReservationCreated')
    * match reservationEvent.key == reservationId
    * match reservationEvent.eventId == '#string'
    * match reservationEvent.eventType == 'ReservationCreated'
    * match reservationEvent.aggregateId == reservationId
    * match reservationEvent.version == 0
    * match reservationEvent.occurredOn == '#number'
    * match reservationEvent.changes == []
    * match reservationEvent.state == { id: '#(reservationId)', hotelId: '#(hotelId)', roomTypeId: 1, guestId: '#(guestId)', start: '#(stayDate)', end: '#(stayDate)', status: 'ON' }
    * match reservationEvent.headers.event_id == reservationEvent.eventId
    * match reservationEvent.headers.event_type == 'ReservationCreated'
    * match reservationEvent.headers.entity_type == 'Reservation'
    * match reservationEvent.headers.occurred_on == '#string'
    * match reservationEvent.headers.schema_version == '1'

    * def inventoryUpdatedEvent = kafka.awaitEvent('poc.roomTypeInventory.v1', inventoryId, 'RoomTypeInventoryUpdated')
    * match inventoryUpdatedEvent.key == inventoryId
    * match inventoryUpdatedEvent.eventId == '#string'
    * match inventoryUpdatedEvent.eventType == 'RoomTypeInventoryUpdated'
    * match inventoryUpdatedEvent.aggregateId == inventoryId
    * match inventoryUpdatedEvent.version == 1
    * match inventoryUpdatedEvent.occurredOn == '#number'
    * match inventoryUpdatedEvent.state == { id: '#(inventoryId)', hotelId: '#(hotelId)', roomTypeId: 1, date: '#(stayDate)', totalInventory: 1, totalReserved: 1 }
    * match inventoryUpdatedEvent.headers.event_id == inventoryUpdatedEvent.eventId
    * match inventoryUpdatedEvent.headers.event_type == 'RoomTypeInventoryUpdated'
    * match inventoryUpdatedEvent.headers.entity_type == 'RoomTypeInventory'
    * match inventoryUpdatedEvent.headers.occurred_on == '#string'
    * match inventoryUpdatedEvent.headers.schema_version == '1'

    Given url 'http://localhost:19081'
    And path '/v1/hotel-reservation', reservationId
    When method get
    Then status 200
    And match response.id == reservationId

    * configure retry = { count: 90, interval: 500 }
    Given url 'http://localhost:19081'
    And path '/v1/informational/hotel-reservation/search'
    And request
      """
      {
        from: '#(stayDate)',
        to: '#(stayDate)',
        hotelIds: ['#(hotelId)'],
        hotelCountries: ['ES'],
        page: 0,
        limit: 10,
        sortDirection: 'ASC',
        sortBy: 'start_date',
        database: 'POSTGRES'
      }
      """
    And retry until responseStatus == 200 && response.data.length > 0 && response.data[0].id == reservationId && response.data[0].hotel && response.data[0].hotel.name == 'E2E Hotel' && response.data[0].hotel.rooms && response.data[0].hotel.rooms.length > 0 && response.data[0].hotel.rooms[0].id == roomId
    When method post
    Then status 200
    And match response.data[0].hotel.name == 'E2E Hotel'
    And match response.data[0].hotel.rooms[*].id contains roomId
    And match response.data[0].hotel.rooms[0].name == 'E2E Room'
