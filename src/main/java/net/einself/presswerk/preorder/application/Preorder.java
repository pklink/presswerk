package net.einself.presswerk.preorder.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record Preorder(long id, String artist, String album, String shop, LocalDate orderedAt,
                       LocalDate releaseDate, Status status, String coverUrl, String articleUrl,
                       String orderUrl, String notes, Instant insertedAt, Instant updatedAt,
                        BigDecimal price, long version) {
    public enum Status {
        PREORDERED, SHIPPED, RECEIVED, CANCELLED;

        public List<Status> quickTargets() {
            return switch (this) {
                case PREORDERED -> List.of(SHIPPED, RECEIVED);
                case SHIPPED -> List.of(RECEIVED);
                case RECEIVED, CANCELLED -> List.of();
            };
        }
    }
}
