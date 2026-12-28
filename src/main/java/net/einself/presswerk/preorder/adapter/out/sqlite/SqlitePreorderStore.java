package net.einself.presswerk.preorder.adapter.out.sqlite;

import io.micronaut.data.exceptions.DataAccessException;
import io.micronaut.transaction.TransactionOperations;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderSort;
import net.einself.presswerk.preorder.application.port.out.PreorderStore;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.sqlite.SQLiteException;

import java.sql.Connection;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import static org.sqlite.SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE;

@SecondaryAdapter
@Singleton
class SqlitePreorderStore implements PreorderStore {
    private final PreorderRepository repository;
    private final TransactionOperations<Connection> transactions;
    private final Clock clock;

    SqlitePreorderStore(PreorderRepository repository, TransactionOperations<Connection> transactions, Clock clock) {
        this.repository = repository;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Override
    public <T> T inWriteTransaction(Supplier<T> operation) {
        try {
            return transactions.executeWrite(transaction -> operation.get());
        } catch (DataAccessException e) {
            if (e.getCause() instanceof SQLiteException sqlite && sqlite.getResultCode() == SQLITE_CONSTRAINT_UNIQUE) {
                throw new Duplicate(e);
            }
            throw e;
        }
    }

    @Override
    public Optional<Preorder> findById(long id) {
        return repository.findById(id).map(PreorderRepository.Row::toPreorder);
    }

    @Override
    public List<Preorder> list(String search, Preorder.Status status, PreorderSort sort) {
        String pattern = search == null || search.isBlank() ? null
                : "%" + search.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        String stored = status == null ? null : storedStatus(status);
        List<PreorderRepository.Row> matches = sort == PreorderSort.ARTIST
                ? repository.listByArtist(pattern, stored)
                : repository.listByReleaseDate(pattern, stored);
        return matches.stream().map(PreorderRepository.Row::toPreorder).toList();
    }

    @Override
    public boolean duplicate(Long id, String artist, String album) {
        return repository.duplicate(id, artist, album);
    }

    @Override
    public long insert(Details details) {
        String timestamp = clock.instant().toString();
        return repository.save(new PreorderRepository.Row(null, details.artist(), details.album(), details.shop(),
                Objects.toString(details.orderedAt(), null), Objects.toString(details.releaseDate(), null),
                storedStatus(details.status()), details.coverUrl(), details.articleUrl(), details.orderUrl(),
                details.notes(), timestamp, timestamp, details.price(), 1)).id();
    }

    @Override
    public boolean updateDetails(long id, long expectedVersion, Details details) {
        return repository.updateDetails(id, expectedVersion, details.artist(), details.album(), details.shop(),
                Objects.toString(details.orderedAt(), null), Objects.toString(details.releaseDate(), null),
                storedStatus(details.status()), details.coverUrl(), details.articleUrl(), details.orderUrl(),
                details.notes(), details.price(), clock.instant().toString()) != 0;
    }

    @Override
    public boolean updateStatus(long id, Preorder.Status expected, Preorder.Status target) {
        return repository.updateStatus(id, storedStatus(expected), storedStatus(target), clock.instant().toString()) != 0;
    }

    @Override
    public void deleteById(long id) {
        repository.deleteById(id);
    }

    private static String storedStatus(Preorder.Status status) {
        return status.name().toLowerCase(Locale.ROOT);
    }
}
