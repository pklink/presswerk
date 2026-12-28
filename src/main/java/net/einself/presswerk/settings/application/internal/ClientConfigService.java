package net.einself.presswerk.settings.application.internal;

import net.einself.presswerk.settings.application.ClientConfig;
import net.einself.presswerk.settings.application.ClientConfig.Setting;
import net.einself.presswerk.settings.application.port.in.GetClientConfig;
import net.einself.presswerk.settings.application.port.in.SaveClientConfig;
import net.einself.presswerk.settings.application.port.out.ClientConfigStore;
import net.einself.presswerk.settings.application.port.out.ClientConfigStore.Change;
import net.einself.presswerk.shared.application.FieldError;
import net.einself.presswerk.shared.application.FieldError.ErrorCode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class ClientConfigService implements GetClientConfig, SaveClientConfig {
    private static final Setting DEFAULT_LANGUAGE = new Setting("en", 0);
    private static final Setting DEFAULT_CURRENCY = new Setting("EUR", 0);

    private final ClientConfigStore store;

    public ClientConfigService(ClientConfigStore store) {
        this.store = store;
    }

    @Override
    public ClientConfig execute() {
        return withDefaults(store.load());
    }

    @Override
    public List<String> availableCurrencies() {
        return SupportedCurrencies.AVAILABLE;
    }

    @Override
    public ClientConfig.WriteResult execute(Edit language, Edit currency) {
        List<Change> changes = new ArrayList<>();
        List<FieldError> errors = new ArrayList<>();
        if (language != null) {
            String value = language.value();
            addChange("language", "en".equals(value) || "de".equals(value) ? value : null,
                    language.expectedVersion(), changes, errors);
        }
        if (currency != null) {
            addChange("currency", SupportedCurrencies.normalizeAndValidate(currency.value()),
                    currency.expectedVersion(), changes, errors);
        }
        if (!errors.isEmpty()) {
            return new ClientConfig.WriteResult(null, errors);
        }

        ClientConfigStore.SaveResult result = store.save(changes);
        if (result.staleKey() != null) {
            return new ClientConfig.WriteResult(null, List.of(new FieldError(result.staleKey(), ErrorCode.STALE_EDIT)));
        }
        return new ClientConfig.WriteResult(withDefaults(result.settings()), List.of());
    }

    private static ClientConfig withDefaults(Map<String, Setting> settings) {
        return new ClientConfig(settings.getOrDefault("language", DEFAULT_LANGUAGE),
                settings.getOrDefault("currency", DEFAULT_CURRENCY));
    }

    private static void addChange(String key, String value, String expectedVersion,
                                  List<Change> changes, List<FieldError> errors) {
        if (value == null) {
            errors.add(new FieldError(key, ErrorCode.INVALID));
            return;
        }
        try {
            changes.add(new Change(key, value, Long.parseLong(expectedVersion)));
        } catch (NumberFormatException e) {
            errors.add(new FieldError(key, ErrorCode.STALE_EDIT));
        }
    }
}
