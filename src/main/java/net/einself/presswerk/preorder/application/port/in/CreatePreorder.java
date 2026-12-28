package net.einself.presswerk.preorder.application.port.in;

import net.einself.presswerk.preorder.application.PreorderWriteResult;

import java.util.Map;

public interface CreatePreorder {
    PreorderWriteResult execute(Map<String, String> input);
}
