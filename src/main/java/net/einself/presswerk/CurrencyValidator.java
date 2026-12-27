package net.einself.presswerk;

import jakarta.inject.Singleton;

import java.util.Locale;

@Singleton
final class CurrencyValidator {
    String validCode(String currency) {
        String input = currency.strip();
        if (!input.matches("[A-Za-z]{3}")) {
            return null;
        }
        String code = input.toUpperCase(Locale.ROOT);
        return Currencies.AVAILABLE.contains(code) ? code : null;
    }
}
