package presswerk;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record Preorder(long id, String artist, String album, String shop, LocalDate orderedAt,
                       LocalDate releaseDate, Status status, String coverUrl, String articleUrl,
                       String orderUrl, String notes, Instant insertedAt, Instant updatedAt,
                       BigDecimal price) {
    public enum Status {
        PREORDERED, SHIPPED, RECEIVED, CANCELLED
    }

    record Draft(String artist, String album, String shop, LocalDate orderedAt, LocalDate releaseDate,
                 Status status, String coverUrl, String articleUrl, String orderUrl, String notes,
                 BigDecimal price) {}
}
