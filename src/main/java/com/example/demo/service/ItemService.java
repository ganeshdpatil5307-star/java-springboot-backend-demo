package com.example.demo.service;

import com.example.demo.dto.ItemRequest;
import com.example.demo.exception.ResourceNotFoundException;
import com.example.demo.model.Item;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;

/**
 * Thread-safe, in-memory item store.
 *
 * <p>DEMO ONLY: data lives in this JVM's memory. It is reset on every restart
 * and is NOT shared between multiple instances. The application itself stays
 * stateless (no HTTP sessions, no local files); replace this class with a
 * database-backed repository for real use.
 */
@Service
public class ItemService {

    private final Map<Long, Item> items = new ConcurrentHashMap<>();
    private final AtomicLong sequence = new AtomicLong();

    public ItemService() {
        seed("Notebook", "A5 dotted notebook, 120 pages", "6.50", 120);
        seed("Mechanical Pencil", "0.5 mm, metal grip", "4.25", 300);
        seed("Desk Lamp", "LED lamp with adjustable colour temperature", "39.90", 25);
    }

    public List<Item> findAll() {
        return items.values().stream()
                .sorted(Comparator.comparingLong(Item::id))
                .toList();
    }

    public Item findById(long id) {
        Item item = items.get(id);
        if (item == null) {
            throw new ResourceNotFoundException("Item with id " + id + " was not found");
        }
        return item;
    }

    public Item create(ItemRequest request) {
        long id = sequence.incrementAndGet();
        String description = request.description() == null ? "" : request.description().strip();
        Item item = new Item(
                id,
                request.name().strip(),
                description,
                request.price(),
                request.quantity(),
                Instant.now());
        items.put(id, item);
        return item;
    }

    private void seed(String name, String description, String price, int quantity) {
        create(new ItemRequest(name, description, new BigDecimal(price), quantity));
    }
}
