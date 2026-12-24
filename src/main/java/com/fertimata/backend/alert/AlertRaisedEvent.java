package com.fertimata.backend.alert;

/** Alert baru tersimpan. Pendengar memakai {@code @TransactionalEventListener} supaya jalan setelah commit. */
public record AlertRaisedEvent(AlertResponse alert) {}
