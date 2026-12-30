package net.einself.presswerk.order.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record Order(UUID id, String artist, String album, String shop, LocalDate orderedAt,
                    LocalDate releaseDate, Status status, String coverUrl, String articleUrl,
                    String orderUrl, String notes, Instant insertedAt, Instant updatedAt,
                    BigDecimal price, long version, boolean preorder, Format format) {
    public enum Format {
        VINYL, CD, SACD, CASSETTE, MINIDISC
    }

    public enum Status {
        ORDERED, SHIPPED, RECEIVED, CANCELLED;

        public List<Status> quickTargets() {
            return switch (this) {
                case ORDERED -> List.of(SHIPPED, RECEIVED);
                case SHIPPED -> List.of(RECEIVED);
                case RECEIVED, CANCELLED -> List.of();
            };
        }
    }
}
