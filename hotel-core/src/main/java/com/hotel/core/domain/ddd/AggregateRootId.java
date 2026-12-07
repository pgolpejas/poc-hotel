package com.hotel.core.domain.ddd;

/**
 * Identity of an aggregate root carrying its native value.
 *
 * @param <T> native type of the identifier (e.g. {@code UUID})
 */
public interface AggregateRootId<T> {

  T value();

}
