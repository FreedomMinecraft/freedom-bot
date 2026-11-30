package ru.freedomminecraft.bot.api;

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ApiConfigTest {

    @Test
    void apiIsOffWithoutKey() {
        assertTrue(ApiConfig.fromEnvironment(Map.of()).isEmpty());
    }

    @Test
    void apiIsOffWithBlankKey() {
        assertTrue(ApiConfig.fromEnvironment(Map.of("API_KEY", "   ")).isEmpty());
    }

    @Test
    void usesDefaultPortWhenPortIsMissing() {
        ApiConfig config = ApiConfig.fromEnvironment(Map.of("API_KEY", "secret")).orElseThrow();

        assertEquals(ApiConfig.DEFAULT_PORT, config.port());
    }

    @Test
    void readsKeyAndPort() {
        ApiConfig config = ApiConfig.fromEnvironment(Map.of(
            "API_KEY", "secret",
            "API_PORT", "9000")).orElseThrow();

        assertEquals("secret", config.key());
        assertEquals(9000, config.port());
    }

    @Test
    void stripsSpacesAroundKey() {
        ApiConfig config = ApiConfig.fromEnvironment(Map.of("API_KEY", "  secret  ")).orElseThrow();

        assertEquals("secret", config.key());
    }

    @Test
    void failsWhenPortIsNotANumber() {
        assertThrows(IllegalStateException.class, () -> ApiConfig.fromEnvironment(Map.of(
            "API_KEY", "secret",
            "API_PORT", "abc")));
    }

    @Test
    void failsWhenPortIsOutOfRange() {
        assertThrows(IllegalStateException.class, () -> ApiConfig.fromEnvironment(Map.of(
            "API_KEY", "secret",
            "API_PORT", "70000")));
    }

    @Test
    void doesNotShowKeyInToString() {
        ApiConfig config = ApiConfig.fromEnvironment(Map.of("API_KEY", "secret")).orElseThrow();

        assertFalse(config.toString().contains("secret"));
    }
}
