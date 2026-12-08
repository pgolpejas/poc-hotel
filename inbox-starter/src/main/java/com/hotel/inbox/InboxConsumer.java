package com.hotel.inbox;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface InboxConsumer {

  String consumerId();

  Backend backend() default Backend.POSTGRESQL;

  enum Backend {
    POSTGRESQL,
    MONGODB
  }
}
