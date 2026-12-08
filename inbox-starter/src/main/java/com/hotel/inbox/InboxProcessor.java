package com.hotel.inbox;

public interface InboxProcessor {

  InboxResult processOnce(String consumerId, String idempotenceId, Runnable handler);
}
