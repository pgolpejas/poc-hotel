package com.hotel.inbox;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "inbox")
public class InboxProperties {

  private boolean enabled;

  private final Postgresql postgresql = new Postgresql();

  private final Mongo mongodb = new Mongo();

  public boolean isEnabled() {
    return this.enabled;
  }

  public void setEnabled(final boolean enabled) {
    this.enabled = enabled;
  }

  public Postgresql getPostgresql() {
    return this.postgresql;
  }

  public Mongo getMongodb() {
    return this.mongodb;
  }

  public static class Postgresql {

    private boolean enabled;

    private boolean initializeSchema;

    public boolean isEnabled() {
      return this.enabled;
    }

    public void setEnabled(final boolean enabled) {
      this.enabled = enabled;
    }

    public boolean isInitializeSchema() {
      return this.initializeSchema;
    }

    public void setInitializeSchema(final boolean initializeSchema) {
      this.initializeSchema = initializeSchema;
    }
  }

  public static class Mongo {

    private boolean enabled;

    private String collection = "inbox_message";

    public boolean isEnabled() {
      return this.enabled;
    }

    public void setEnabled(final boolean enabled) {
      this.enabled = enabled;
    }

    public String getCollection() {
      return this.collection;
    }

    public void setCollection(final String collection) {
      this.collection = collection;
    }
  }
}
