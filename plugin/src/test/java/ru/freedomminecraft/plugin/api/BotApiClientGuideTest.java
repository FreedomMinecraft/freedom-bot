package ru.freedomminecraft.plugin.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import ru.freedomminecraft.common.api.BotApi;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest.ClanInfo;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest.RaceCount;

class BotApiClientGuideTest {
    private static final String KEY = "test-key";
    private final Map<String, Received> received = new ConcurrentHashMap<>();
    private HttpServer server;
    private BotApiClient client;
    private volatile int responseCode = 204;

    @BeforeEach
    void startBot() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/guide/", exchange -> {
            try (exchange) {
                received.put(exchange.getRequestURI().getPath(), new Received(
                    exchange.getRequestMethod(),
                    exchange.getRequestHeaders().getFirst(BotApi.KEY_HEADER),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)
                ));
                exchange.sendResponseHeaders(responseCode, -1);
            }
        });
        server.start();
        URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
        client = new BotApiClient(uri, KEY, Duration.ofSeconds(2),
            Logger.getLogger(getClass().getName()));
    }

    @AfterEach
    void stopBot() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void sendsBothSnapshotsWithTheApiKeyAndAccepts204() throws Exception {
        var races = new RaceSnapshotRequest(7, List.of(new RaceCount("Человек", 4)));
        var clans = new ClanSnapshotRequest(7, List.of(new ClanInfo(
            "11111111-2222-3333-4444-555555555555", "Фонд",
            "11111111-2222-3333-4444-555555555556", "Leader", List.of(), 1
        )));

        client.publishRaces(races).get(5, TimeUnit.SECONDS);
        client.publishClans(clans).get(5, TimeUnit.SECONDS);

        assertRequest("/api/guide/races", RaceSnapshotRequest.class, races);
        assertRequest("/api/guide/clans", ClanSnapshotRequest.class, clans);
    }

    @Test
    void emptyClanListIsStillSentAnd409IsAFailure() {
        responseCode = 409;
        var error = assertThrows(ExecutionException.class, () ->
            client.publishClans(new ClanSnapshotRequest(6, List.of())).get(5, TimeUnit.SECONDS)
        );

        assertTrue(error.getCause().getMessage().contains("HTTP 409"));
        assertRequest("/api/guide/clans", ClanSnapshotRequest.class,
            new ClanSnapshotRequest(6, List.of()));
    }

    @Test
    void guideRevisionAdvancesAfterRestart(@TempDir Path temp) {
        Path file = temp.resolve("guide-order.txt");
        var first = new PersistentRequestOrder(file, 0);
        long lastSent = first.getAsLong();

        var restarted = new PersistentRequestOrder(file, 0);
        assertTrue(lastSent > 0);
        assertTrue(restarted.getAsLong() > lastSent);
    }

    private <T> void assertRequest(String path, Class<T> type, T expected) {
        Received request = received.get(path);
        assertEquals("POST", request.method());
        assertEquals(KEY, request.key());
        assertEquals(expected, new Gson().fromJson(request.body(), type));
    }

    private record Received(String method, String key, String body) {}
}
