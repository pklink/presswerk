package net.einself.presswerk.settings;

public final class GetClientConfig {
    private final ClientConfigStore store;

    public GetClientConfig(ClientConfigStore store) {
        this.store = store;
    }

    public ClientConfig execute() {
        return ClientConfig.withDefaults(store.load());
    }
}
