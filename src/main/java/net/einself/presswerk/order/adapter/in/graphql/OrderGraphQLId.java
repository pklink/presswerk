package net.einself.presswerk.order.adapter.in.graphql;

import net.einself.presswerk.order.application.OrderWriteResult;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;

import java.util.List;

final class OrderGraphQLId {
    static final FieldError NOT_FOUND = new FieldError("id", ErrorCode.NOT_FOUND);
    static final OrderWriteResult WRITE_NOT_FOUND = new OrderWriteResult(null, List.of(NOT_FOUND));

    private OrderGraphQLId() {}

    static Long parse(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
