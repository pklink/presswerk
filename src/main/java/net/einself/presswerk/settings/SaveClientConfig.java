package net.einself.presswerk.settings;

import net.einself.presswerk.FieldError;
import net.einself.presswerk.FieldError.ErrorCode;

import java.util.ArrayList;
import java.util.List;

public final class SaveClientConfig {
    public record Edit(String value, String expectedVersion) {}

    private final ClientConfigStore store;

    public SaveClientConfig(ClientConfigStore store) {
        this.store = store;
    }

    public ClientConfig.WriteResult execute(Edit language, Edit currency) {
        List<ClientConfig.Change> changes = new ArrayList<>();
        List<FieldError> errors = new ArrayList<>();
        if (language != null) {
            String value = language.value();
            addChange("language", "en".equals(value) || "de".equals(value) ? value : null,
                    language.expectedVersion(), changes, errors);
        }
        if (currency != null) {
            addChange("currency", Currencies.validCode(currency.value()), currency.expectedVersion(), changes, errors);
        }
        if (!errors.isEmpty()) {
            return new ClientConfig.WriteResult(null, errors);
        }

        ClientConfigStore.SaveResult result = store.save(changes);
        if (result.staleKey() != null) {
            return new ClientConfig.WriteResult(null, List.of(new FieldError(result.staleKey(), ErrorCode.STALE_EDIT)));
        }
        return new ClientConfig.WriteResult(ClientConfig.withDefaults(result.settings()), List.of());
    }

    private static void addChange(String key, String value, String expectedVersion,
                                  List<ClientConfig.Change> changes, List<FieldError> errors) {
        if (value == null) {
            errors.add(new FieldError(key, ErrorCode.INVALID));
            return;
        }
        try {
            changes.add(new ClientConfig.Change(key, value, Long.parseLong(expectedVersion)));
        } catch (NumberFormatException e) {
            errors.add(new FieldError(key, ErrorCode.STALE_EDIT));
        }
    }
}
