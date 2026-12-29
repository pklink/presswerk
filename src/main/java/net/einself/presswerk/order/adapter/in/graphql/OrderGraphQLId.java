package net.einself.presswerk.order.adapter.in.graphql;

import net.einself.presswerk.order.application.OrderWriteResult;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;

import java.util.List;
import java.util.UUID;

final class OrderGraphQLId {
    static final FieldError NOT_FOUND = new FieldError("id", ErrorCode.NOT_FOUND);
    static final OrderWriteResult WRITE_NOT_FOUND = new OrderWriteResult(null, List.of(NOT_FOUND));

    private OrderGraphQLId() {}

    static UUID parse(String value) {
        try {
            UUID id = UUID.fromString(value);
            return id.version() == 7 && id.variant() == 2 && id.toString().equalsIgnoreCase(value) ? id : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
