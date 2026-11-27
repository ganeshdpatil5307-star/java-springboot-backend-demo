package com.example.demo.model;

import java.math.BigDecimal;
import java.time.Instant;

/** Immutable domain object. */
public record Item(
        long id,
        String name,
        String description,
        BigDecimal price,
        int quantity,
        Instant createdAt) {
}
