package net.einself.presswerk.preorder.application.port.out;

import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderSort;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public interface PreorderStore {
    record Details(String artist, String album, String shop, LocalDate orderedAt, LocalDate releaseDate,
                   Preorder.Status status, String coverUrl, String articleUrl, String orderUrl, String notes,
                   BigDecimal price) {}

    final class Duplicate extends RuntimeException {
        public Duplicate(Throwable cause) {
            super(cause);
        }
    }

    // Keep the writes and reads of a single operation in the same transaction.
    <T> T inWriteTransaction(Supplier<T> operation);

    Optional<Preorder> findById(long id);

    List<Preorder> list(String search, Preorder.Status status, PreorderSort sort);

    boolean duplicate(Long id, String artist, String album);

    long insert(Details details, Instant now);

    boolean updateDetails(long id, long expectedVersion, Details details, Instant now);

    boolean updateStatus(long id, Preorder.Status expected, Preorder.Status target, Instant now);

    void deleteById(long id);
}
