package net.einself.presswerk.order.application.internal;

import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;

final class OrderErrors {
    static final FieldError NOT_FOUND = new FieldError("id", ErrorCode.NOT_FOUND);
    static final FieldError DUPLICATE = new FieldError(OrderDraft.Field.ARTIST.key, ErrorCode.DUPLICATE);
    static final FieldError STALE_EDIT = new FieldError("version", ErrorCode.STALE_EDIT);

    private OrderErrors() {}
}
