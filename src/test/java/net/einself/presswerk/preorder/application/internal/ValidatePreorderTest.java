package net.einself.presswerk.preorder.application.internal;

import net.einself.presswerk.preorder.application.port.in.ValidatePreorder;
import net.einself.presswerk.preorder.application.port.out.PreorderStore;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;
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
        ValidatePreorder validatePreorder = new ValidatePreorderService(store);

        // Act
        List<FieldError> errors = validatePreorder.execute(null, Map.of("album", "  Album  "));

        // Assert
        assertEquals(List.of(new FieldError("artist", ErrorCode.DUPLICATE)), errors);
    }
}
