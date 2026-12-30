package net.einself.presswerk.order.adapter.out.postgresql;

import io.micronaut.transaction.TransactionOperations;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.OrderSort;
import net.einself.presswerk.order.application.port.out.OrderStore;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;

import java.sql.Connection;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@SecondaryAdapter
@Singleton
class PostgresOrderStore implements OrderStore {
    private final OrderRepository repository;
    private final TransactionOperations<Connection> transactions;
    private final Clock clock;

    PostgresOrderStore(OrderRepository repository, TransactionOperations<Connection> transactions, Clock clock) {
        this.repository = repository;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Override
    public <T> T inWriteTransaction(Supplier<T> operation) {
        return transactions.executeWrite(transaction -> operation.get());
    }

    @Override
    public Optional<Order> findById(UUID id) {
        return repository.findById(id).map(OrderRepository.Row::toOrder);
    }

    @Override
    public List<Order> list(String search, Order.Status status, OrderSort sort) {
        String pattern = search == null || search.isBlank() ? null
                : "%" + search.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        String stored = status == null ? null : storedStatus(status);
        List<OrderRepository.Row> matches = sort == OrderSort.ARTIST
                ? repository.listByArtist(pattern, stored)
                : repository.listByReleaseDate(pattern, stored);
        return matches.stream().map(OrderRepository.Row::toOrder).toList();
    }

    @Override
    public UUID insert(Details details) {
        OffsetDateTime timestamp = now();
        return repository.save(new OrderRepository.Row(null, details.artist(), details.album(), details.shop(),
                details.orderedAt(), details.releaseDate(),
                storedStatus(details.status()), details.coverUrl(), details.articleUrl(), details.orderUrl(),
                details.notes(), timestamp, timestamp, details.price(), 1, details.preorder(),
                details.format().name())).id();
    }

    @Override
    public boolean updateDetails(UUID id, long expectedVersion, Details details) {
        return repository.updateDetails(id, expectedVersion, details.artist(), details.album(), details.shop(),
                details.orderedAt(), details.releaseDate(),
                storedStatus(details.status()), details.coverUrl(), details.articleUrl(), details.orderUrl(),
                details.notes(), details.price(), now(), details.preorder(), details.format().name()) != 0;
    }

    @Override
    public boolean updateStatus(UUID id, Order.Status expected, Order.Status target) {
        return repository.updateStatus(id, storedStatus(expected), storedStatus(target), now()) != 0;
    }

    @Override
    public void deleteById(UUID id) {
        repository.deleteById(id);
    }

    private OffsetDateTime now() {
        return clock.instant().atOffset(ZoneOffset.UTC);
    }

    private static String storedStatus(Order.Status status) {
        return status.name().toLowerCase(Locale.ROOT);
    }
}
