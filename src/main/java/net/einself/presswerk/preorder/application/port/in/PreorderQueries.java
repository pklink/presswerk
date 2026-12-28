package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.Dashboard;
import net.einself.presswerk.preorder.application.Preorder;
import net.einself.presswerk.preorder.application.PreorderSort;

import java.util.List;

public interface PreorderQueries {
    Preorder get(long id);

    List<Preorder> list(String search, Preorder.Status status, PreorderSort sort);

    Dashboard dashboard();

    List<Preorder.Status> quickTargets(Preorder.Status status);
}
