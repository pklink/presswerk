package net.einself.presswerk.preorder.configuration;

import io.micronaut.context.annotation.Factory;
import jakarta.inject.Singleton;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.internal.CreatePreorderService;
import net.einself.presswerk.preorder.application.internal.DeletePreorderService;
import net.einself.presswerk.preorder.application.internal.GetDashboardService;
import net.einself.presswerk.preorder.application.internal.QuickUpdatePreorderStatusService;
import net.einself.presswerk.preorder.application.internal.UpdatePreorderService;
import net.einself.presswerk.preorder.application.internal.ValidatePreorderService;
import net.einself.presswerk.preorder.application.port.in.CreatePreorder;
import net.einself.presswerk.preorder.application.port.in.DeletePreorder;
import net.einself.presswerk.preorder.application.port.in.GetDashboard;
import net.einself.presswerk.preorder.application.port.in.GetPreorder;
import net.einself.presswerk.preorder.application.port.in.GetQuickTargets;
import net.einself.presswerk.preorder.application.port.in.ListPreorders;
import net.einself.presswerk.preorder.application.port.in.QuickUpdatePreorderStatus;
import net.einself.presswerk.preorder.application.port.in.UpdatePreorder;
import net.einself.presswerk.preorder.application.port.in.ValidatePreorder;
import net.einself.presswerk.preorder.application.port.out.PreorderStore;

import java.time.Clock;
import java.time.ZoneOffset;

@Factory
class PreorderBeans {
    @Singleton
    Clock preorderClock() {
        return Clock.tickSeconds(ZoneOffset.UTC);
    }

    @Singleton
    GetPreorder getPreorder(PreorderStore store) {
        return id -> store.findById(id).orElse(null);
    }

    @Singleton
    ListPreorders listPreorders(PreorderStore store) {
        return store::list;
    }

    @Singleton
    GetDashboard getDashboard(PreorderStore store) {
        return new GetDashboardService(store);
    }

    @Singleton
    GetQuickTargets getQuickTargets() {
        return Preorder.Status::quickTargets;
    }

    @Singleton
    ValidatePreorder validatePreorder(PreorderStore store) {
        return new ValidatePreorderService(store);
    }

    @Singleton
    CreatePreorder createPreorder(PreorderStore store) {
        return new CreatePreorderService(store);
    }

    @Singleton
    UpdatePreorder updatePreorder(PreorderStore store) {
        return new UpdatePreorderService(store);
    }

    @Singleton
    DeletePreorder deletePreorder(PreorderStore store) {
        return new DeletePreorderService(store);
    }

    @Singleton
    QuickUpdatePreorderStatus quickUpdatePreorderStatus(PreorderStore store) {
        return new QuickUpdatePreorderStatusService(store);
    }
}
