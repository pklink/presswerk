package net.einself.presswerk.preorder.adapter.in.graphql;

import net.einself.presswerk.preorder.application.PreorderWriteResult;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;

import java.util.List;

final class PreorderGraphQLId {
    static final FieldError NOT_FOUND = new FieldError("id", ErrorCode.NOT_FOUND);
    static final PreorderWriteResult WRITE_NOT_FOUND = new PreorderWriteResult(null, List.of(NOT_FOUND));

    private PreorderGraphQLId() {}

    static Long parse(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
