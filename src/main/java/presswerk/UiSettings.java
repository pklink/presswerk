package presswerk;

import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Value;
import org.slf4j.LoggerFactory;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Context
class UiSettings {
    final String language;
    final String currency;

    UiSettings(@Value("${presswerk.config-path}") String configPath, ObjectMapper json) {
        String defaultLanguage = "en";
        String defaultCurrency = "EUR";
        try (var input = Files.newInputStream(Path.of(configPath))) {
            var config = json.readTree(input);
            var languageNode = config.path("default_locale");
            var currencyNode = config.path("currency");
            if (languageNode.isString() && supports(languageNode.asString())) {
                defaultLanguage = languageNode.asString();
            }
            if (currencyNode.isString() && !currencyNode.asString().isBlank()) {
                defaultCurrency = currencyNode.asString();
            }
        } catch (IOException | tools.jackson.core.JacksonException e) {
            LoggerFactory.getLogger(UiSettings.class).warn("Could not load {}, using defaults", configPath);
        }
        language = defaultLanguage;
        currency = defaultCurrency;
    }

    static boolean supports(String language) {
        return "en".equals(language) || "de".equals(language);
    }
}
