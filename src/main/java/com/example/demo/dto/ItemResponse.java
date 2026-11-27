package com.example.demo.dto;

import com.example.demo.model.Item;
import java.math.BigDecimal;
import java.time.Instant;

/** API representation of an item. Keeps the domain model decoupled from the JSON contract. */
public record ItemResponse(
        long id,
        String name,
        String description,
        BigDecimal price,
        int quantity,
        Instant createdAt) {

    public static ItemResponse from(Item item) {
        return new ItemResponse(
                item.id(), item.name(), item.description(), item.price(), item.quantity(), item.createdAt());
    }
}
