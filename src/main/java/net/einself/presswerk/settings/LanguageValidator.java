package net.einself.presswerk.settings;

import jakarta.inject.Singleton;

@Singleton
public final class LanguageValidator {
    public boolean isValid(String language) {
        return "en".equals(language) || "de".equals(language);
    }
}
