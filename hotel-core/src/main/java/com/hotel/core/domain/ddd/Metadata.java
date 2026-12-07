package com.hotel.core.domain.ddd;

import java.time.Instant;

/**
 * Auditable metadata of an aggregate following the snapshot pattern: created /
 * updated / deleted pairs are always fully present or absent.
 *
 * <p>Invariants: {@code updatedAt >= createdAt}, {@code deletedAt >= updatedAt}
 * and deleted pair never partially set.</p>
 */
public record Metadata(Instant createdAt, String createdBy, Instant updatedAt, String updatedBy,
    Instant deletedAt, String deletedBy) {

  public Metadata {
    DomainValidator.valueObject("Metadata")
        .notNull("createdAt", createdAt)
        .notNull("createdBy", createdBy)
        .isTrue("updated pair must be fully present or absent",
            (updatedAt == null) == (updatedBy == null))
        .isTrue("updatedAt can not be before createdAt",
            createdAt == null || updatedAt == null || !updatedAt.isBefore(createdAt))
        .isTrue("deleted pair must be fully present or absent",
            (deletedAt == null) == (deletedBy == null))
        .isTrue("deleted requires an update first", deletedAt == null || updatedAt != null)
        .isTrue("deletedAt can not be before updatedAt",
            deletedAt == null || updatedAt == null || !deletedAt.isBefore(updatedAt))
        .validate();
  }

  public static Metadata create(final Instant now, final String user) {
    return new Metadata(now, user, null, null, null, null);
  }

  public boolean isDeleted() {
    return this.deletedAt != null;
  }

  public Metadata update(final Instant now, final String user) {
    return new Metadata(this.createdAt, this.createdBy, now, user, this.deletedAt, this.deletedBy);
  }

  public Metadata delete(final Instant now, final String user) {
    return new Metadata(this.createdAt, this.createdBy, this.updatedAt, this.updatedBy, now, user);
  }
}
