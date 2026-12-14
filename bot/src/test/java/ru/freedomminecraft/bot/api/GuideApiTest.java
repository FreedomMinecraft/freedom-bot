package ru.freedomminecraft.bot.api;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.guide.GuideSync;
import ru.freedomminecraft.bot.guide.InMemoryGuideRepository;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;
import ru.freedomminecraft.bot.twofactor.InMemoryLoginAttemptRepository;
import ru.freedomminecraft.bot.twofactor.InMemoryTrustedIpRepository;
import ru.freedomminecraft.bot.twofactor.LoginConfirmation;
import ru.freedomminecraft.common.api.BotApi;
import ru.freedomminecraft.common.api.link.LinkResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuideApiTest {
    private static final String ID = "11111111-1111-4111-8111-111111111111";
    private static final String RACES = """
        {"revision":5,"races":[{"name":"Эльф","playerCount":3}]}
        """;
    private static final String CLANS = """
        {"revision":2,"clans":[{"clanUuid":"11111111-1111-4111-8111-111111111111",
        "tag":"FOX","leaderUuid":"22222222-2222-4222-8222-222222222222",
        "leaderNick":"Alex","deputyNicks":["Max"],"memberCount":4}]}
        """;

    @Test
    void acceptsSnapshotsAndChecksRequests() throws Exception {
        var guide = new GuideSync(new InMemoryGuideRepository());
        var login = new LoginConfirmation(new InMemoryLinkRepository(),
            new InMemoryConsentRepository(), new InMemoryTrustedIpRepository(),
            new InMemoryLoginAttemptRepository(), (chat, reply) -> {}, Clock.systemUTC());
        var server = new ApiServer(0, new ApiKeyCheck("test"), RateLimiter.perMinute(100),
            (code, player, nick) -> LinkResult.CONFIRM_SENT, login, guide);
        server.start();
        try (var client = HttpClient.newHttpClient()) {
            String races = BotApi.RACE_SNAPSHOT_PATH;
            String clans = BotApi.CLAN_SNAPSHOT_PATH;
            var http = new Requests(client, server.port());
            assertEquals(401, http.post(races, RACES, "wrong"));
            assertEquals(204, http.post(races, RACES, "test"));
            assertEquals(204, http.post(races, RACES, "test"));
            assertTrue(guide.clans().load().isEmpty());
            assertEquals(204, http.post(clans, CLANS, "test"));
            String next = CLANS.replace(":2,", ":3,").replace("FOX", "CAT");
            assertEquals(204, http.post(clans, next, "test"));
            assertEquals(204, http.post(clans, CLANS, "test"));
            var clan = guide.clans().load().orElseThrow().clans().getFirst();
            assertEquals(UUID.fromString(ID), clan.id());
            assertEquals("CAT", clan.name());
            assertEquals("Alex", clan.leader());
            assertEquals(List.of("Max"), clan.deputies());
            assertEquals(4, clan.members());
            assertEquals("", clan.description());
            assertEquals(400, http.post(clans, next.replace(ID, "bad"), "test"));
            assertEquals(400, http.post(races, RACES.replace(":3}", ":-1}"), "test"));
            assertEquals(400, http.post(races, "{\"revision\":9,\"races\":[{\"name\":\"A\"}]}", "test"));
            assertEquals(413, http.post(races, " ".repeat(1048577), "test"));
            assertEquals(204, http.post(races, " ".repeat(17000) + RACES, "test"));
            assertEquals(3, guide.races().load().orElseThrow().races().getFirst().players());
        } finally {
            server.stop();
        }
    }

    private record Requests(HttpClient client, int port) {
        int post(String path, String json, String key) throws Exception {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header(BotApi.KEY_HEADER, key)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json)).build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 204) assertEquals("", response.body());
            return response.statusCode();
        }
    }
}
