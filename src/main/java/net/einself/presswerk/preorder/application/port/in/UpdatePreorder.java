package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.PreorderWriteResult;

import java.util.Map;

public interface UpdatePreorder {
    PreorderWriteResult execute(long id, String expectedVersion, Map<String, String> input);
}
