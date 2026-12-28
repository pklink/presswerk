package net.einself.presswerk.settings.application;

import net.einself.presswerk.shared.application.FieldError;

import java.util.List;

public record ClientConfig(Setting language, Setting currency) {
    public record Setting(String value, long version) {}

    public record WriteResult(ClientConfig clientConfig, List<FieldError> errors) {}
}
