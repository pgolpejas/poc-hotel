package com.hotel.core.domain.ddd;

/**
 * Value object contract: exposes its semantic value. Validation happens in the
 * compact constructor of each implementation.
 *
 * @param <T> native value type
 */
public interface ValueObject<T> {

  T value();

}
