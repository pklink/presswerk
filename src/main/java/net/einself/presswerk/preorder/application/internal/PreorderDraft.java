package net.einself.presswerk.preorder.application.internal;

import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.port.out.PreorderStore.Details;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.ALBUM;
import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.ARTICLE_URL;
import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.ARTIST;
import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.COVER_URL;
import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.NOTES;
import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.ORDERED_AT;
import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.ORDER_URL;
import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.PRICE;
import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.RELEASE_DATE;
import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.SHOP;
import static net.einself.presswerk.preorder.application.internal.PreorderDraft.Field.STATUS;

record PreorderDraft(Details details, Set<PreorderDraft.Field> suppliedFields, List<FieldError> errors) {
    enum Field {
        ARTIST("artist"), ALBUM("album"), SHOP("shop"), ORDERED_AT("orderedAt"),
        RELEASE_DATE("releaseDate"), STATUS("status"), COVER_URL("coverUrl"),
        ARTICLE_URL("articleUrl"), ORDER_URL("orderUrl"), NOTES("notes"), PRICE("price");

        final String key;

        Field(String key) {
            this.key = key;
        }
    }

    private static final BigDecimal PRICE_LIMIT = BigDecimal.valueOf(1_000_000_000);

    static PreorderDraft parse(Map<String, String> input, boolean creating) {
        Set<Field> suppliedFields = EnumSet.noneOf(Field.class);
        for (Field field : Field.values()) {
            if (input.containsKey(field.key)) {
                suppliedFields.add(field);
            }
        }

        List<FieldError> errors = new ArrayList<>();
        if (creating && !suppliedFields.contains(ALBUM)) {
            errors.add(new FieldError(ALBUM.key, ErrorCode.REQUIRED));
        }
        Details details = new Details(
                text(input, ARTIST, errors),
                text(input, ALBUM, errors),
                text(input, SHOP, errors),
                date(input, ORDERED_AT, errors),
                date(input, RELEASE_DATE, errors),
                creating && !suppliedFields.contains(STATUS) ? Preorder.Status.PREORDERED : status(input, errors),
                text(input, COVER_URL, errors),
                text(input, ARTICLE_URL, errors),
                text(input, ORDER_URL, errors),
                text(input, NOTES, errors),
                price(input, errors));
        return new PreorderDraft(details, Set.copyOf(suppliedFields), List.copyOf(errors));
    }

    Details applyTo(Preorder existing) {
        return new Details(
                suppliedFields.contains(ARTIST) ? details.artist() : existing.artist(),
                suppliedFields.contains(ALBUM) ? details.album() : existing.album(),
                suppliedFields.contains(SHOP) ? details.shop() : existing.shop(),
                suppliedFields.contains(ORDERED_AT) ? details.orderedAt() : existing.orderedAt(),
                suppliedFields.contains(RELEASE_DATE) ? details.releaseDate() : existing.releaseDate(),
                suppliedFields.contains(STATUS) ? details.status() : existing.status(),
                suppliedFields.contains(COVER_URL) ? details.coverUrl() : existing.coverUrl(),
                suppliedFields.contains(ARTICLE_URL) ? details.articleUrl() : existing.articleUrl(),
                suppliedFields.contains(ORDER_URL) ? details.orderUrl() : existing.orderUrl(),
                suppliedFields.contains(NOTES) ? details.notes() : existing.notes(),
                suppliedFields.contains(PRICE) ? details.price() : existing.price());
    }

    private static String text(Map<String, String> input, Field field, List<FieldError> errors) {
        String value = input.get(field.key);
        if (value == null || value.isBlank()) {
            if ((field == ALBUM || field == STATUS) && input.containsKey(field.key)) {
                errors.add(new FieldError(field.key, ErrorCode.REQUIRED));
            }
            return null;
        }
        return field == ARTIST || field == ALBUM ? value.strip() : value;
    }

    private static LocalDate date(Map<String, String> input, Field field, List<FieldError> errors) {
        String value = text(input, field, errors);
        if (value == null) {
            return null;
        }
        if (value.length() == 10) {
            try {
                return LocalDate.parse(value);
            } catch (DateTimeParseException e) {
                errors.add(new FieldError(field.key, ErrorCode.INVALID));
                return null;
            }
        }
        errors.add(new FieldError(field.key, ErrorCode.INVALID));
        return null;
    }

    private static Preorder.Status status(Map<String, String> input, List<FieldError> errors) {
        String value = text(input, STATUS, errors);
        if (value == null) {
            return null;
        }
        try {
            return Preorder.Status.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            errors.add(new FieldError(STATUS.key, ErrorCode.INVALID));
            return null;
        }
    }

    private static BigDecimal price(Map<String, String> input, List<FieldError> errors) {
        String value = text(input, PRICE, errors);
        if (value == null) {
            return null;
        }
        BigDecimal price;
        try {
            price = new BigDecimal(value);
        } catch (NumberFormatException e) {
            errors.add(new FieldError(PRICE.key, ErrorCode.INVALID));
            return null;
        }
        if (price.signum() < 0 || price.compareTo(PRICE_LIMIT) >= 0) {
            errors.add(new FieldError(PRICE.key, ErrorCode.OUT_OF_RANGE));
        }
        if (price.scale() > 2) {
            errors.add(new FieldError(PRICE.key, ErrorCode.TOO_MANY_DECIMAL_PLACES));
        }
        return price;
    }
}
