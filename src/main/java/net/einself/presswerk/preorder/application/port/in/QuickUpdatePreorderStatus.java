package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderWriteResult;

public interface QuickUpdatePreorderStatus {
    PreorderWriteResult execute(long id, Preorder.Status expected, Preorder.Status target);
}
