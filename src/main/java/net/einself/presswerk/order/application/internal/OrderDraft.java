package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.order.application.port.out.OrderStore.Details;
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

import static net.einself.presswerk.order.application.internal.OrderDraft.Field.ALBUM;
import static net.einself.presswerk.order.application.internal.OrderDraft.Field.ARTICLE_URL;
import static net.einself.presswerk.order.application.internal.OrderDraft.Field.ARTIST;
import static net.einself.presswerk.order.application.internal.OrderDraft.Field.COVER_URL;
import static net.einself.presswerk.order.application.internal.OrderDraft.Field.FORMAT;
import static net.einself.presswerk.order.application.internal.OrderDraft.Field.NOTES;
import static net.einself.presswerk.order.application.internal.OrderDraft.Field.ORDERED_AT;
import static net.einself.presswerk.order.application.internal.OrderDraft.Field.ORDER_URL;
import static net.einself.presswerk.order.application.internal.OrderDraft.Field.PRICE;
import static net.einself.presswerk.order.application.internal.OrderDraft.Field.RELEASE_DATE;
import static net.einself.presswerk.order.application.internal.OrderDraft.Field.SHOP;
import static net.einself.presswerk.order.application.internal.OrderDraft.Field.STATUS;

record OrderDraft(Details details, Set<OrderDraft.Field> suppliedFields, List<FieldError> errors) {
    enum Field {
        ARTIST("artist"), ALBUM("album"), SHOP("shop"), ORDERED_AT("orderedAt"),
        RELEASE_DATE("releaseDate"), STATUS("status"), COVER_URL("coverUrl"),
        ARTICLE_URL("articleUrl"), ORDER_URL("orderUrl"), NOTES("notes"), PRICE("price"), PREORDER("preorder"),
        FORMAT("format");

        final String key;

        Field(String key) {
            this.key = key;
        }
    }

    private static final BigDecimal PRICE_LIMIT = BigDecimal.valueOf(1_000_000_000);

    static OrderDraft parse(Map<String, ?> input, boolean creating) {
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
                creating && !suppliedFields.contains(STATUS) ? Order.Status.ORDERED : status(input, errors),
                text(input, COVER_URL, errors),
                text(input, ARTICLE_URL, errors),
                text(input, ORDER_URL, errors),
                text(input, NOTES, errors),
                price(input, errors),
                preorder(input, errors),
                format(input, errors));
        return new OrderDraft(details, Set.copyOf(suppliedFields), List.copyOf(errors));
    }

    Details applyTo(Order existing) {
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
                suppliedFields.contains(PRICE) ? details.price() : existing.price(),
                suppliedFields.contains(Field.PREORDER) ? details.preorder() : existing.preorder(),
                suppliedFields.contains(FORMAT) ? details.format() : existing.format());
    }

    private static Order.Format format(Map<String, ?> input, List<FieldError> errors) {
        if (!input.containsKey(FORMAT.key)) {
            return Order.Format.VINYL;
        }
        Object value = input.get(FORMAT.key);
        if (value instanceof Order.Format format) {
            return format;
        }
        errors.add(new FieldError(FORMAT.key, value == null ? ErrorCode.REQUIRED : ErrorCode.INVALID));
        return null;
    }

    private static boolean preorder(Map<String, ?> input, List<FieldError> errors) {
        String key = Field.PREORDER.key;
        if (input.get(key) instanceof Boolean preorder) {
            return preorder;
        }
        if (input.containsKey(key)) {
            errors.add(new FieldError(key, input.get(key) == null ? ErrorCode.REQUIRED : ErrorCode.INVALID));
        }
        return false;
    }

    private static String text(Map<String, ?> input, Field field, List<FieldError> errors) {
        Object raw = input.get(field.key);
        if (raw != null && !(raw instanceof String)) {
            errors.add(new FieldError(field.key, ErrorCode.INVALID));
            return null;
        }
        String value = (String) raw;
        if (value != null && value.indexOf('\0') >= 0) {
            errors.add(new FieldError(field.key, ErrorCode.INVALID));
            return null;
        }
        if (value == null || value.isBlank()) {
            if ((field == ALBUM || field == STATUS) && input.containsKey(field.key)) {
                errors.add(new FieldError(field.key, ErrorCode.REQUIRED));
            }
            return null;
        }
        return field == ARTIST || field == ALBUM ? value.strip() : value;
    }

    private static LocalDate date(Map<String, ?> input, Field field, List<FieldError> errors) {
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

    private static Order.Status status(Map<String, ?> input, List<FieldError> errors) {
        String value = text(input, STATUS, errors);
        if (value == null) {
            return null;
        }
        try {
            return Order.Status.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            errors.add(new FieldError(STATUS.key, ErrorCode.INVALID));
            return null;
        }
    }

    private static BigDecimal price(Map<String, ?> input, List<FieldError> errors) {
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
