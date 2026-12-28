package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.Preorder;

public interface GetPreorder {
    Preorder execute(long id);
}
