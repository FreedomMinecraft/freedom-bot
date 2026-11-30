package ru.freedomminecraft.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DefaultConfigTest {

    private YamlConfiguration config;

    @BeforeEach
    void readConfig() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/config.yml")) {
            assertNotNull(in, "config.yml не найден в ресурсах");
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                config = YamlConfiguration.loadConfiguration(reader);
            }
        }
    }

    @Test
    void apiKeyIsNotCommitted() {
        assertEquals("", config.getString("api-key"));
    }

    @Test
    void botUrlUsesHttps() {
        assertTrue(config.getString("bot-url").startsWith("https://"));
    }

    @Test
    void timeoutAndCooldownArePositive() {
        assertTrue(config.getInt("timeout-seconds") > 0);
        assertTrue(config.getInt("cooldown-seconds") > 0);
    }
}
