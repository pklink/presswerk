package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.order.application.Order;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrderDraftTest {
    @ParameterizedTest
    @CsvSource(value = {"false, 'Keep me'", "true, NULL"}, nullValues = "NULL")
    void distinguishesOmittedNotesFromExplicitNull(boolean sendNull, String expectedNotes) {
        // Arrange
        Order existing = new Order(UUID.fromString("019b76d0-0000-7000-8000-000000000001"),
                null, "Album", null, null, null, Order.Status.ORDERED,
                null, null, null, "Keep me", Instant.EPOCH, Instant.EPOCH, null, 1, true, Order.Format.CD);
        Map<String, String> input = new HashMap<>(Map.of("album", "Edited album"));
        if (sendNull) {
            input.put("notes", null);
        }

        // Act
        OrderDraft draft = OrderDraft.parse(input, false);

        // Assert
        assertEquals(expectedNotes, draft.applyTo(existing).notes());
    }

    @ParameterizedTest
    @CsvSource(value = {"NULL, REQUIRED", "Digital, INVALID"}, nullValues = "NULL")
    void rejectsAnExplicitInvalidFormat(String format, ErrorCode expectedError) {
        // Arrange
        Map<String, ?> input = Collections.singletonMap("format", format);

        // Act
        OrderDraft draft = OrderDraft.parse(input, false);

        // Assert
        assertEquals(List.of(new FieldError("format", expectedError)), draft.errors());
    }
}
