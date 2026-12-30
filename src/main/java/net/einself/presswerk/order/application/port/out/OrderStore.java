package net.einself.presswerk.order.application.port.out;

import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.OrderSort;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@SecondaryPort
public interface OrderStore {
    record Details(String artist, String album, String shop, LocalDate orderedAt, LocalDate releaseDate,
                   Order.Status status, String coverUrl, String articleUrl, String orderUrl, String notes,
                   BigDecimal price, boolean preorder, Order.Format format) {}

    // Keep the writes and reads of a single operation in the same transaction.
    <T> T inWriteTransaction(Supplier<T> operation);

    Optional<Order> findById(UUID id);

    List<Order> list(String search, Order.Status status, OrderSort sort);

    UUID insert(Details details);

    boolean updateDetails(UUID id, long expectedVersion, Details details);

    boolean updateStatus(UUID id, Order.Status expected, Order.Status target);

    void deleteById(UUID id);
}
