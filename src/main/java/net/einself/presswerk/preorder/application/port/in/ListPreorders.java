package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderSort;

import java.util.List;

public interface ListPreorders {
    List<Preorder> execute(String search, Preorder.Status status, PreorderSort sort);
}
