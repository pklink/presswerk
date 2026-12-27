package net.einself.presswerk;

import jakarta.inject.Singleton;

@Singleton
final class LanguageValidator {
    boolean isValid(String language) {
        return "en".equals(language) || "de".equals(language);
    }
}
