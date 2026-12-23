package presswerk;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Value;

@Context
class UiSettings {
    final String language;
    final String currency;

    UiSettings(@Value("${presswerk.default-locale}") String defaultLocale,
               @Value("${presswerk.currency}") String displayCurrency) {
        language = supports(defaultLocale) ? defaultLocale : "en";
        currency = displayCurrency.isBlank() ? "EUR" : displayCurrency;
    }

    static boolean supports(String language) {
        return "en".equals(language) || "de".equals(language);
    }
}
