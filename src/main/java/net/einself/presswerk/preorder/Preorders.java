package net.einself.presswerk.preorder;

import jakarta.inject.Singleton;
import net.einself.presswerk.FieldError;
import net.einself.presswerk.FieldError.ErrorCode;
import org.sqlite.SQLiteException;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.sqlite.SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE;
import static net.einself.presswerk.preorder.Preorder.Field.ALBUM;
import static net.einself.presswerk.preorder.Preorder.Field.ARTIST;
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

    Preorders(PreorderRepository repository) {
        this.repository = repository;
    }

    public Preorder find(long id) throws SQLException {
        return repository.find(id);
    }

    public List<Preorder> list(String search, Preorder.Status status, Sort sort) throws SQLException {
        return repository.list(search, status, sort);
    }

    public Dashboard dashboard() throws SQLException {
        return Dashboard.fromReleaseOrder(list(null, null, Sort.RELEASE_DATE));
    }

    public WriteResult create(Map<String, String> input) throws SQLException {
        return save(null, 0, input);
    }

    public WriteResult update(long id, String expectedVersion, Map<String, String> input) throws SQLException {
        long version;
        try {
            version = Long.parseLong(expectedVersion);
        } catch (NumberFormatException e) {
            return new WriteResult(null, List.of(STALE_EDIT));
        }
        return save(id, version, input);
    }

    public DeleteResult delete(long id) throws SQLException {
        repository.delete(id);
        return new DeleteResult(true, List.of());
    }

    public WriteResult quickUpdateStatus(long id, Preorder.Status expected, Preorder.Status target) throws SQLException {
        if (!expected.quickTargets().contains(target)) {
            return new WriteResult(null, List.of(new FieldError(STATUS.key, ErrorCode.INVALID_TRANSITION)));
        }
        Preorder preorder = repository.quickUpdateStatus(id, expected, target);
        return preorder == null
                ? new WriteResult(null, List.of(new FieldError(STATUS.key, ErrorCode.CONFLICT)))
                : result(preorder);
    }

    public List<FieldError> validate(Long id, Map<String, String> input) throws SQLException {
        Draft draft = parse(input, id == null);
        if (!draft.errors().isEmpty()) {
            return draft.errors();
        }
        Preorder existing = id == null ? null : repository.find(id);
        if (id != null && existing == null) {
            return List.of(NOT_FOUND);
        }
        String artist = existing == null ? null : existing.artist();
        String album = existing == null ? null : existing.album();
        return repository.duplicate(id, (String) draft.values().getOrDefault(ARTIST, artist),
                (String) draft.values().getOrDefault(ALBUM, album)) ? List.of(DUPLICATE) : List.of();
    }

    private WriteResult save(Long id, long expectedVersion, Map<String, String> input) throws SQLException {
        Draft draft = parse(input, id == null);
        if (!draft.errors().isEmpty()) {
            return new WriteResult(null, draft.errors());
        }
        try {
            if (id == null) {
                return result(repository.insert(draft.values()));
            }
            Preorder updated = repository.update(id, expectedVersion, draft.values());
            if (updated == null && repository.find(id) != null) {
                return new WriteResult(null, List.of(STALE_EDIT));
            }
            return result(updated);
        } catch (SQLiteException e) {
            if (e.getResultCode() == SQLITE_CONSTRAINT_UNIQUE) {
                return new WriteResult(null, List.of(DUPLICATE));
            }
            throw e;
        }
    }

    private static WriteResult result(Preorder preorder) {
        return preorder == null ? new WriteResult(null, List.of(NOT_FOUND)) : new WriteResult(preorder, List.of());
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
