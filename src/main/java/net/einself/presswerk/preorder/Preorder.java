package net.einself.presswerk.preorder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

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

    enum Field {
        ARTIST("artist"), ALBUM("album"), SHOP("shop"), ORDERED_AT("orderedAt"),
        RELEASE_DATE("releaseDate"), STATUS("status"), COVER_URL("coverUrl"),
        ARTICLE_URL("articleUrl"), ORDER_URL("orderUrl"), NOTES("notes"), PRICE("price");

        final String key;

        Field(String key) {
            this.key = key;
        }

        String column() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
