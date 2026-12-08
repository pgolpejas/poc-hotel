package com.hotel.inbox;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InboxPropertiesTest {

  @Test
  void exposesBackendAndAdapterSettings() {
    final InboxProperties properties = new InboxProperties();
    properties.setEnabled(true);
    properties.getPostgresql().setEnabled(true);
    properties.getMongodb().setEnabled(true);
    properties.getPostgresql().setInitializeSchema(true);
    properties.getMongodb().setCollection("inbox");

    assertThat(properties.isEnabled()).isTrue();
    assertThat(properties.getPostgresql().isEnabled()).isTrue();
    assertThat(properties.getMongodb().isEnabled()).isTrue();
    assertThat(properties.getPostgresql().isInitializeSchema()).isTrue();
    assertThat(properties.getMongodb().getCollection()).isEqualTo("inbox");
  }
}
