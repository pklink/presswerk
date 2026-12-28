package net.einself.presswerk.shared.application;

public record FieldError(String field, ErrorCode code) {
    public enum ErrorCode {
        REQUIRED, INVALID, OUT_OF_RANGE, TOO_MANY_DECIMAL_PLACES, DUPLICATE, NOT_FOUND, INVALID_TRANSITION, CONFLICT,
        STALE_EDIT
    }
}
