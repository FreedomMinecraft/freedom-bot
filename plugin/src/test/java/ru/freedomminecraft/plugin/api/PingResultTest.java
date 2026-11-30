package ru.freedomminecraft.plugin.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class PingResultTest {

    @Test
    void knownStatuses() {
        assertEquals(PingResult.OK, PingResult.fromStatus(200));
        assertEquals(PingResult.UNAUTHORIZED, PingResult.fromStatus(401));
        assertEquals(PingResult.TOO_MANY_REQUESTS, PingResult.fromStatus(429));
    }

    @Test
    void anyOtherStatusMeansUnavailable() {
        assertEquals(PingResult.UNAVAILABLE, PingResult.fromStatus(404));
        assertEquals(PingResult.UNAVAILABLE, PingResult.fromStatus(500));
        assertEquals(PingResult.UNAVAILABLE, PingResult.fromStatus(502));
    }
}
