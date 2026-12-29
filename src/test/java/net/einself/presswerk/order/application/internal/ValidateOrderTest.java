package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.order.application.port.in.ValidateOrder;
import net.einself.presswerk.order.application.port.out.OrderStore;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ValidateOrderTest {
    @Test
    void reportsADuplicateAfterTrimmingTheAlbum() {
        // Arrange
        OrderStore store = mock(OrderStore.class);
        when(store.duplicate(null, null, "Album")).thenReturn(true);
        ValidateOrder validateOrder = new ValidateOrderService(store);

        // Act
        List<FieldError> errors = validateOrder.execute(null, Map.of("album", "  Album  "));

        // Assert
        assertEquals(List.of(new FieldError("artist", ErrorCode.DUPLICATE)), errors);
    }
}
