package net.einself.presswerk.order.application.port.out;

import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.OrderSort;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

@SecondaryPort
public interface OrderStore {
    record Details(String artist, String album, String shop, LocalDate orderedAt, LocalDate releaseDate,
                   Order.Status status, String coverUrl, String articleUrl, String orderUrl, String notes,
                   BigDecimal price, boolean preorder) {}

    final class Duplicate extends RuntimeException {
        public Duplicate(Throwable cause) {
            super(cause);
        }
    }

    // Keep the writes and reads of a single operation in the same transaction.
    <T> T inWriteTransaction(Supplier<T> operation);

    Optional<Order> findById(long id);

    List<Order> list(String search, Order.Status status, OrderSort sort);

    boolean duplicate(Long id, String artist, String album);

    long insert(Details details);

    boolean updateDetails(long id, long expectedVersion, Details details);

    boolean updateStatus(long id, Order.Status expected, Order.Status target);

    void deleteById(long id);
}
