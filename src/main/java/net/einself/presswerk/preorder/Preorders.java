package net.einself.presswerk.preorder;

import io.micronaut.data.exceptions.DataAccessException;
import io.micronaut.transaction.TransactionOperations;
import jakarta.inject.Singleton;
import net.einself.presswerk.FieldError;
import net.einself.presswerk.FieldError.ErrorCode;
import org.sqlite.SQLiteException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import static org.sqlite.SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE;
import static net.einself.presswerk.preorder.Preorder.Field.ALBUM;
import static net.einself.presswerk.preorder.Preorder.Field.ARTICLE_URL;
import static net.einself.presswerk.preorder.Preorder.Field.ARTIST;
import static net.einself.presswerk.preorder.Preorder.Field.COVER_URL;
import static net.einself.presswerk.preorder.Preorder.Field.NOTES;
import static net.einself.presswerk.preorder.Preorder.Field.ORDERED_AT;
import static net.einself.presswerk.preorder.Preorder.Field.ORDER_URL;
import static net.einself.presswerk.preorder.Preorder.Field.PRICE;
import static net.einself.presswerk.preorder.Preorder.Field.RELEASE_DATE;
import static net.einself.presswerk.preorder.Preorder.Field.SHOP;
import static net.einself.presswerk.preorder.Preorder.Field.STATUS;

@Singleton
public class Preorders {
    public enum Sort {
        RELEASE_DATE, ARTIST
    }

    public record WriteResult(Preorder preorder, List<FieldError> errors) {}

    public record DeleteResult(boolean deleted, List<FieldError> errors) {}

    private record Draft(Map<Preorder.Field, Object> values, List<FieldError> errors) {}

    private static final FieldError DUPLICATE = new FieldError(ARTIST.key, ErrorCode.DUPLICATE);
    public static final FieldError NOT_FOUND = new FieldError("id", ErrorCode.NOT_FOUND);
    private static final FieldError STALE_EDIT = new FieldError("version", ErrorCode.STALE_EDIT);
    private static final BigDecimal PRICE_LIMIT = BigDecimal.valueOf(1_000_000_000);

    private final PreorderRepository repository;
    private final TransactionOperations<Connection> transactions;

    Preorders(PreorderRepository repository, TransactionOperations<Connection> transactions) {
        this.repository = repository;
        this.transactions = transactions;
    }

    public Preorder find(long id) {
        return repository.findById(id).map(PreorderRepository.Row::toPreorder).orElse(null);
    }

    public List<Preorder> list(String search, Preorder.Status status, Sort sort) {
        String pattern = search == null || search.isBlank() ? null
                : "%" + search.strip().replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        String stored = status == null ? null : storedStatus(status);
        List<PreorderRepository.Row> matches = sort == Sort.ARTIST
                ? repository.listByArtist(pattern, stored)
                : repository.listByReleaseDate(pattern, stored);
        return matches.stream().map(PreorderRepository.Row::toPreorder).toList();
    }

    public Dashboard dashboard() {
        return Dashboard.fromReleaseOrder(list(null, null, Sort.RELEASE_DATE));
    }

    public WriteResult create(Map<String, String> input) {
        return save(null, 0, input);
    }

    public WriteResult update(long id, String expectedVersion, Map<String, String> input) {
        long version;
        try {
            version = Long.parseLong(expectedVersion);
        } catch (NumberFormatException e) {
            return new WriteResult(null, List.of(STALE_EDIT));
        }
        return save(id, version, input);
    }

    public DeleteResult delete(long id) {
        repository.deleteById(id);
        return new DeleteResult(true, List.of());
    }

    public WriteResult quickUpdateStatus(long id, Preorder.Status expected, Preorder.Status target) {
        if (!expected.quickTargets().contains(target)) {
            return new WriteResult(null, List.of(new FieldError(STATUS.key, ErrorCode.INVALID_TRANSITION)));
        }
        return transactions.executeWrite(transaction -> {
            int updated = repository.updateStatus(id, storedStatus(expected), storedStatus(target), now());
            return updated == 0
                    ? new WriteResult(null, List.of(new FieldError(STATUS.key, ErrorCode.CONFLICT)))
                    : saved(id);
        });
    }

    public List<FieldError> validate(Long id, Map<String, String> input) {
        Draft draft = parse(input, id == null);
        if (!draft.errors().isEmpty()) {
            return draft.errors();
        }
        Preorder existing = id == null ? null : find(id);
        if (id != null && existing == null) {
            return List.of(NOT_FOUND);
        }
        String artist = existing == null ? null : existing.artist();
        String album = existing == null ? null : existing.album();
        return repository.duplicate(id, (String) draft.values().getOrDefault(ARTIST, artist),
                (String) draft.values().getOrDefault(ALBUM, album)) ? List.of(DUPLICATE) : List.of();
    }

    private WriteResult save(Long id, long expectedVersion, Map<String, String> input) {
        Draft draft = parse(input, id == null);
        if (!draft.errors().isEmpty()) {
            return new WriteResult(null, draft.errors());
        }
        try {
            return transactions.executeWrite(transaction -> id == null
                    ? insert(draft.values())
                    : update(id, expectedVersion, draft.values()));
        } catch (DataAccessException e) {
            if (e.getCause() instanceof SQLiteException sqlite && sqlite.getResultCode() == SQLITE_CONSTRAINT_UNIQUE) {
                return new WriteResult(null, List.of(DUPLICATE));
            }
            throw e;
        }
    }

    private WriteResult insert(Map<Preorder.Field, Object> values) {
        String now = now();
        PreorderRepository.Row inserted = repository.save(new PreorderRepository.Row(null,
                (String) values.get(ARTIST), (String) values.get(ALBUM), (String) values.get(SHOP),
                Objects.toString(values.get(ORDERED_AT), null), Objects.toString(values.get(RELEASE_DATE), null),
                storedStatus((Preorder.Status) values.get(STATUS)), (String) values.get(COVER_URL),
                (String) values.get(ARTICLE_URL), (String) values.get(ORDER_URL), (String) values.get(NOTES),
                now, now, (BigDecimal) values.get(PRICE), 1));
        return saved(inserted.id());
    }

    private WriteResult update(long id, long expectedVersion, Map<Preorder.Field, Object> values) {
        PreorderRepository.Row existing = repository.findById(id).orElse(null);
        if (existing == null) {
            return new WriteResult(null, List.of(NOT_FOUND));
        }
        if (existing.version() != expectedVersion) {
            return new WriteResult(null, List.of(STALE_EDIT));
        }
        if (values.isEmpty()) {
            return new WriteResult(existing.toPreorder(), List.of());
        }

        String status = values.containsKey(STATUS) ? storedStatus((Preorder.Status) values.get(STATUS)) : existing.status();
        int updated = repository.updateDetails(id, expectedVersion,
                (String) values.getOrDefault(ARTIST, existing.artist()),
                (String) values.getOrDefault(ALBUM, existing.album()),
                (String) values.getOrDefault(SHOP, existing.shop()),
                Objects.toString(values.getOrDefault(ORDERED_AT, existing.orderedAt()), null),
                Objects.toString(values.getOrDefault(RELEASE_DATE, existing.releaseDate()), null),
                status,
                (String) values.getOrDefault(COVER_URL, existing.coverUrl()),
                (String) values.getOrDefault(ARTICLE_URL, existing.articleUrl()),
                (String) values.getOrDefault(ORDER_URL, existing.orderUrl()),
                (String) values.getOrDefault(NOTES, existing.notes()),
                (BigDecimal) values.getOrDefault(PRICE, existing.price()),
                now());
        return updated == 0 ? new WriteResult(null, List.of(STALE_EDIT)) : saved(id);
    }

    private WriteResult saved(long id) {
        return new WriteResult(repository.findById(id).orElseThrow().toPreorder(), List.of());
    }

    private static String storedStatus(Preorder.Status status) {
        return status.name().toLowerCase(Locale.ROOT);
    }

    private static String now() {
        return Instant.now().truncatedTo(ChronoUnit.SECONDS).toString();
    }

    private static Draft parse(Map<String, String> input, boolean creating) {
        Map<Preorder.Field, Object> values = new EnumMap<>(Preorder.Field.class);
        List<FieldError> errors = new ArrayList<>();
        if (creating) {
            values.put(STATUS, Preorder.Status.PREORDERED);
            if (!input.containsKey(ALBUM.key)) {
                errors.add(new FieldError(ALBUM.key, ErrorCode.REQUIRED));
            }
        }
        for (Preorder.Field field : Preorder.Field.values()) {
            if (!input.containsKey(field.key)) {
                continue;
            }
            String value = input.get(field.key);
            if (value == null || value.isBlank()) {
                if (field == ALBUM || field == STATUS) {
                    errors.add(new FieldError(field.key, ErrorCode.REQUIRED));
                } else {
                    values.put(field, null);
                }
                continue;
            }

            try {
                switch (field) {
                    case ARTIST, ALBUM -> values.put(field, value.strip());
                    case STATUS -> values.put(field, Preorder.Status.valueOf(value.toUpperCase(Locale.ROOT)));
                    case ORDERED_AT, RELEASE_DATE -> {
                        if (value.length() != 10) {
                            errors.add(new FieldError(field.key, ErrorCode.INVALID));
                        } else {
                            values.put(field, LocalDate.parse(value));
                        }
                    }
                    case PRICE -> {
                        BigDecimal price = new BigDecimal(value);
                        if (price.signum() < 0 || price.compareTo(PRICE_LIMIT) >= 0) {
                            errors.add(new FieldError(field.key, ErrorCode.OUT_OF_RANGE));
                        }
                        if (price.scale() > 2) {
                            errors.add(new FieldError(field.key, ErrorCode.TOO_MANY_DECIMAL_PLACES));
                        }
                        values.put(field, price);
                    }
                    default -> values.put(field, value);
                }
            } catch (IllegalArgumentException | DateTimeParseException e) {
                errors.add(new FieldError(field.key, ErrorCode.INVALID));
            }
        }
        return new Draft(values, List.copyOf(errors));
    }
}
