package net.einself.presswerk.settings.configuration;

import io.micronaut.context.annotation.Bean;
import io.micronaut.context.annotation.Factory;
import jakarta.inject.Singleton;
import net.einself.presswerk.settings.application.internal.ClientConfigService;
import net.einself.presswerk.settings.application.internal.SupportedCurrencies;
import net.einself.presswerk.settings.application.port.in.GetClientConfig;
import net.einself.presswerk.settings.application.port.in.ListAvailableCurrencies;
import net.einself.presswerk.settings.application.port.in.SaveClientConfig;
import net.einself.presswerk.settings.application.port.out.ClientConfigStore;

@Factory
class SettingsBeans {
    @Singleton
    @Bean(typed = {GetClientConfig.class, SaveClientConfig.class})
    ClientConfigService clientConfig(ClientConfigStore store) {
        return new ClientConfigService(store);
    }

    @Singleton
    ListAvailableCurrencies listAvailableCurrencies() {
        return new SupportedCurrencies();
    }
}
