package ru.freedomminecraft.plugin.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import ru.freedomminecraft.common.api.link.LinkResult;

class LinkReplyTest {

    @Test
    void everyBotResultHasReply() {
        for (LinkResult result : LinkResult.values()) {
            assertEquals(result.name(), LinkReply.from(result).name());
        }
    }

    @Test
    void onlyConfirmIsSuccess() {
        assertTrue(LinkReply.CONFIRM_SENT.isSuccess());
        for (LinkReply reply : LinkReply.values()) {
            if (reply != LinkReply.CONFIRM_SENT) {
                assertFalse(reply.isSuccess(), reply.name());
            }
        }
    }
}
