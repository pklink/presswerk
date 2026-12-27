package net.einself.presswerk.settings;

import net.einself.presswerk.FieldError;

import java.util.List;

public record ClientConfig(Setting language, Setting currency) {
    static final Setting DEFAULT_LANGUAGE = new Setting("en", 0);
    static final Setting DEFAULT_CURRENCY = new Setting("EUR", 0);

    public record Setting(String value, long version) {}

    public record Change(String key, String value, long expectedVersion) {}

    public record WriteResult(ClientConfig clientConfig, List<FieldError> errors) {}
}
