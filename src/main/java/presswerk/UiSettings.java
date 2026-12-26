package presswerk;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Value;

@Context
class UiSettings {
    final String language;
    final String currency;
    final String graphqlPath;

    UiSettings(@Value("${presswerk.default-locale}") String defaultLocale,
               @Value("${presswerk.currency}") String displayCurrency,
               @Value("${graphql.path:/graphql}") String graphqlPath) {
        language = supports(defaultLocale) ? defaultLocale : "en";
        currency = displayCurrency.isBlank() ? "EUR" : displayCurrency;
        this.graphqlPath = graphqlPath;
    }

    static boolean supports(String language) {
        return "en".equals(language) || "de".equals(language);
    }
}
