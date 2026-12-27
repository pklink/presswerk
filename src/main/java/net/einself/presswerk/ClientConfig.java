package net.einself.presswerk;

import java.util.List;

record ClientConfig(Setting language, Setting currency) {
    static final Setting DEFAULT_LANGUAGE = new Setting("en", 0);
    static final Setting DEFAULT_CURRENCY = new Setting("EUR", 0);

    record Setting(String value, long version) {}

    record Change(String key, String value, long expectedVersion) {}

    record WriteResult(ClientConfig clientConfig, List<Preorders.FieldError> errors) {}
}
