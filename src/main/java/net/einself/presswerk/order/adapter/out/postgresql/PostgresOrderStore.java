package net.einself.presswerk.order.adapter.out.postgresql;

import io.micronaut.data.exceptions.DataAccessException;
import io.micronaut.transaction.TransactionOperations;
import jakarta.inject.Singleton;
import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.OrderSort;
import net.einself.presswerk.order.application.port.out.OrderStore;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.postgresql.util.PSQLException;
import org.postgresql.util.PSQLState;
import org.postgresql.util.ServerErrorMessage;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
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
        try {
            return transactions.executeWrite(transaction -> {
                // Serialize writes so concurrent exclusion checks cannot deadlock on each other.
                try (Statement statement = transaction.getConnection().createStatement()) {
                    statement.execute("LOCK TABLE orders IN SHARE ROW EXCLUSIVE MODE");
                } catch (SQLException e) {
                    throw new DataAccessException("Cannot lock orders for writing", e);
                }
                return operation.get();
            });
        } catch (DataAccessException e) {
            if (e.getCause() instanceof PSQLException postgres
                    && PSQLState.EXCLUSION_VIOLATION.getState().equals(postgres.getSQLState())) {
                ServerErrorMessage error = postgres.getServerErrorMessage();
                if (error != null && "orders_artist_album_key".equals(error.getConstraint())) {
                    throw new Duplicate(e);
                }
            }
            throw e;
        }
    }

    @Override
    public Optional<Order> findById(long id) {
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
    public boolean duplicate(Long id, String artist, String album) {
        return repository.duplicate(id, artist, album);
    }

    @Override
    public long insert(Details details) {
        OffsetDateTime timestamp = now();
        return repository.save(new OrderRepository.Row(null, details.artist(), details.album(), details.shop(),
                details.orderedAt(), details.releaseDate(),
                storedStatus(details.status()), details.coverUrl(), details.articleUrl(), details.orderUrl(),
                details.notes(), timestamp, timestamp, details.price(), 1, details.preorder())).id();
    }

    @Override
    public boolean updateDetails(long id, long expectedVersion, Details details) {
        return repository.updateDetails(id, expectedVersion, details.artist(), details.album(), details.shop(),
                details.orderedAt(), details.releaseDate(),
                storedStatus(details.status()), details.coverUrl(), details.articleUrl(), details.orderUrl(),
                details.notes(), details.price(), now(), details.preorder()) != 0;
    }

    @Override
    public boolean updateStatus(long id, Order.Status expected, Order.Status target) {
        return repository.updateStatus(id, storedStatus(expected), storedStatus(target), now()) != 0;
    }

    @Override
    public void deleteById(long id) {
        repository.deleteById(id);
    }

    private OffsetDateTime now() {
        return clock.instant().atOffset(ZoneOffset.UTC);
    }

    private static String storedStatus(Order.Status status) {
        return status.name().toLowerCase(Locale.ROOT);
    }
}
