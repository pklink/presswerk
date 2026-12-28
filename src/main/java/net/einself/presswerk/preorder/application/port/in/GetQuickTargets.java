package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.Preorder;

import java.util.List;

public interface GetQuickTargets {
    List<Preorder.Status> execute(Preorder.Status status);
}
