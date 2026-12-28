package net.einself.presswerk.preorder.application;

import net.einself.presswerk.FieldError;
import net.einself.presswerk.FieldError.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ValidatePreorderTest {
    @Test
    void reportsADuplicateAfterTrimmingTheAlbum() {
        // Arrange
        PreorderStore store = mock(PreorderStore.class);
        when(store.duplicate(null, null, "Album")).thenReturn(true);
        ValidatePreorder validatePreorder = new ValidatePreorder(store);

        // Act
        List<FieldError> errors = validatePreorder.execute(null, Map.of("album", "  Album  "));

        // Assert
        assertEquals(List.of(new FieldError("artist", ErrorCode.DUPLICATE)), errors);
    }
}
