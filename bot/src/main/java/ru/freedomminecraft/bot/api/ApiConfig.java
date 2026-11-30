package ru.freedomminecraft.bot.api;

import java.util.Map;
import java.util.Optional;

public record ApiConfig(String key, int port) {

    public static final String KEY_VARIABLE = "API_KEY";
    public static final String PORT_VARIABLE = "API_PORT";
    public static final int DEFAULT_PORT = 8080;

    public static Optional<ApiConfig> fromEnvironment(Map<String, String> environment) {
        String key = environment.get(KEY_VARIABLE);
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new ApiConfig(key.strip(), readPort(environment)));
    }

    private static int readPort(Map<String, String> environment) {
        String value = environment.get(PORT_VARIABLE);
        if (value == null || value.isBlank()) {
            return DEFAULT_PORT;
        }
        int port;
        try {
            port = Integer.parseInt(value.strip());
        } catch (NumberFormatException e) {
            throw new IllegalStateException(
                "Переменная " + PORT_VARIABLE + " должна быть числом, а не: " + value);
        }
        if (port < 1 || port > 65535) {
            throw new IllegalStateException(
                "Переменная " + PORT_VARIABLE + " должна быть от 1 до 65535, а не: " + port);
        }
        return port;
    }

    @Override
    public String toString() {
        return "ApiConfig[key=***, port=" + port + "]";
    }
}
