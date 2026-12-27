package net.einself.presswerk.graphql;

import graphql.schema.DataFetchingEnvironment;
import graphql.schema.idl.TypeRuntimeWiring;
import jakarta.inject.Singleton;
import net.einself.presswerk.FieldError;
import net.einself.presswerk.FieldError.ErrorCode;
import net.einself.presswerk.settings.ClientConfig;
import net.einself.presswerk.settings.ClientConfigRepository;
import net.einself.presswerk.settings.Currencies;
import net.einself.presswerk.settings.CurrencyValidator;
import net.einself.presswerk.settings.LanguageValidator;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Singleton
class ClientConfigDataFetchers {
    private final ClientConfigRepository settings;
    private final LanguageValidator languageValidator;
    private final CurrencyValidator currencyValidator;

    ClientConfigDataFetchers(ClientConfigRepository settings, LanguageValidator languageValidator,
                             CurrencyValidator currencyValidator) {
        this.settings = settings;
        this.languageValidator = languageValidator;
        this.currencyValidator = currencyValidator;
    }

    ClientConfig clientConfig(DataFetchingEnvironment env) throws SQLException {
        return settings.clientConfig();
    }

    ClientConfig.WriteResult saveClientConfig(DataFetchingEnvironment env) throws SQLException {
        Map<String, Map<String, String>> input = env.getArgument("input");
        List<ClientConfig.Change> changes = new ArrayList<>();
        List<FieldError> errors = new ArrayList<>();
        Map<String, String> language = input.get("language");
        if (language != null) {
            String value = language.get("value");
            addSettingChange("language", languageValidator.isValid(value) ? value : null,
                    language.get("expectedVersion"), changes, errors);
        }
        Map<String, String> currency = input.get("currency");
        if (currency != null) {
            addSettingChange("currency", currencyValidator.validCode(currency.get("value")),
                    currency.get("expectedVersion"), changes, errors);
        }
        if (!errors.isEmpty()) {
            return new ClientConfig.WriteResult(null, errors);
        }
        return settings.saveClientConfig(changes);
    }

    TypeRuntimeWiring.Builder fields(TypeRuntimeWiring.Builder type) {
        return type
                .dataFetcher("availableCurrencies", env -> Currencies.AVAILABLE)
                .dataFetcher("preferredLanguages", env -> List.of(env.<ClientConfig>getSource().language().value()))
                .dataFetcher("currency", env -> env.<ClientConfig>getSource().currency().value())
                .dataFetcher("languageVersion", env -> env.<ClientConfig>getSource().language().version())
                .dataFetcher("currencyVersion", env -> env.<ClientConfig>getSource().currency().version());
    }

    private static void addSettingChange(String key, String value, String expectedVersion,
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
