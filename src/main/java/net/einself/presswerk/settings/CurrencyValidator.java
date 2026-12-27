package net.einself.presswerk.settings;

import jakarta.inject.Singleton;

import java.util.Locale;

@Singleton
public final class CurrencyValidator {
    public String validCode(String currency) {
        String input = currency.strip();
        if (!input.matches("[A-Za-z]{3}")) {
            return null;
        }
        String code = input.toUpperCase(Locale.ROOT);
        return Currencies.AVAILABLE.contains(code) ? code : null;
    }
}
