package net.einself.presswerk.preorder.application;

import net.einself.presswerk.FieldError;
import net.einself.presswerk.FieldError.ErrorCode;

public final class PreorderErrors {
    public static final FieldError NOT_FOUND = new FieldError("id", ErrorCode.NOT_FOUND);
    static final FieldError DUPLICATE = new FieldError(PreorderDraft.Field.ARTIST.key, ErrorCode.DUPLICATE);
    static final FieldError STALE_EDIT = new FieldError("version", ErrorCode.STALE_EDIT);

    private PreorderErrors() {}
}
