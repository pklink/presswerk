package net.einself.presswerk.settings;

import net.einself.presswerk.FieldError;

import java.util.List;
import java.util.Map;

public record ClientConfig(Setting language, Setting currency) {
    private static final Setting DEFAULT_LANGUAGE = new Setting("en", 0);
    private static final Setting DEFAULT_CURRENCY = new Setting("EUR", 0);

    public record Setting(String value, long version) {}

    public record Change(String key, String value, long expectedVersion) {}

    public record WriteResult(ClientConfig clientConfig, List<FieldError> errors) {}

    static ClientConfig withDefaults(Map<String, Setting> settings) {
        return new ClientConfig(settings.getOrDefault("language", DEFAULT_LANGUAGE),
                settings.getOrDefault("currency", DEFAULT_CURRENCY));
    }
}
