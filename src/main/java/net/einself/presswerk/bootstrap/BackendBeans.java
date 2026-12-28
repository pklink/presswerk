package net.einself.presswerk.bootstrap;

import io.micronaut.context.annotation.Factory;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.CreatePreorder;
import net.einself.presswerk.preorder.application.DeletePreorder;
import net.einself.presswerk.preorder.application.PreorderQueries;
import net.einself.presswerk.preorder.application.PreorderStore;
import net.einself.presswerk.preorder.application.QuickUpdatePreorderStatus;
import net.einself.presswerk.preorder.application.UpdatePreorder;
import net.einself.presswerk.preorder.application.ValidatePreorder;
import net.einself.presswerk.settings.ClientConfigStore;
import net.einself.presswerk.settings.GetClientConfig;
import net.einself.presswerk.settings.SaveClientConfig;

@Factory
class BackendBeans {
    @Singleton
    PreorderQueries preorderQueries(PreorderStore store) {
        return new PreorderQueries(store);
    }

    @Singleton
    ValidatePreorder validatePreorder(PreorderStore store) {
        return new ValidatePreorder(store);
    }

    @Singleton
    CreatePreorder createPreorder(PreorderStore store) {
        return new CreatePreorder(store);
    }

    @Singleton
    UpdatePreorder updatePreorder(PreorderStore store) {
        return new UpdatePreorder(store);
    }

    @Singleton
    DeletePreorder deletePreorder(PreorderStore store) {
        return new DeletePreorder(store);
    }

    @Singleton
    QuickUpdatePreorderStatus quickUpdatePreorderStatus(PreorderStore store) {
        return new QuickUpdatePreorderStatus(store);
    }

    @Singleton
    GetClientConfig getClientConfig(ClientConfigStore store) {
        return new GetClientConfig(store);
    }

    @Singleton
    SaveClientConfig saveClientConfig(ClientConfigStore store) {
        return new SaveClientConfig(store);
    }
}
