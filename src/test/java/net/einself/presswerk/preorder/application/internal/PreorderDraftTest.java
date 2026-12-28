package net.einself.presswerk.preorder.application.internal;

import net.einself.presswerk.preorder.application.Preorder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PreorderDraftTest {
    @ParameterizedTest
    @CsvSource(value = {"false, 'Keep me'", "true, NULL"}, nullValues = "NULL")
    void distinguishesOmittedNotesFromExplicitNull(boolean sendNull, String expectedNotes) {
        // Arrange
        Preorder existing = new Preorder(1, null, "Album", null, null, null, Preorder.Status.PREORDERED,
                null, null, null, "Keep me", Instant.EPOCH, Instant.EPOCH, null, 1);
        Map<String, String> input = new HashMap<>(Map.of("album", "Edited album"));
        if (sendNull) {
            input.put("notes", null);
        }

        // Act
        PreorderDraft draft = PreorderDraft.parse(input, false);

        // Assert
        assertEquals(expectedNotes, draft.applyTo(existing).notes());
    }
}
