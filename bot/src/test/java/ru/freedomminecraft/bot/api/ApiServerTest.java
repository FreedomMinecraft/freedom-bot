package ru.freedomminecraft.bot.api;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.common.api.link.LinkResult;
import ru.freedomminecraft.common.api.BotApi;
import ru.freedomminecraft.bot.twofactor.LoginConfirmation;
import ru.freedomminecraft.bot.twofactor.InMemoryLoginAttemptRepository;
import ru.freedomminecraft.bot.twofactor.InMemoryTrustedIpRepository;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ApiServerTest {

    private static final String KEY = "test-key";

    private static final String STEVE = "8667ba71-b85a-4004-af54-457a9734eed7";
    private String lastCode;
    private UUID lastPlayer;
    private String lastNick;

    private ApiServer server;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void startServer() throws IOException {
        startWithLinks(new InMemoryLinkRepository());
    }

    private void startWithLinks(InMemoryLinkRepository links) throws IOException {
        RateLimiter limiter = new RateLimiter(
            2, Duration.ofMinutes(1), System::currentTimeMillis);

        var login = new LoginConfirmation(
            links,
            new InMemoryConsentRepository(),
            new InMemoryTrustedIpRepository(),
            new InMemoryLoginAttemptRepository(),
            (chat, reply) -> {},
            Clock.systemUTC());

        server = new ApiServer(0, new ApiKeyCheck(KEY),
            limiter, (code, playerId, nick) -> {
            lastCode = code;
            lastPlayer = playerId;
            lastNick = nick;
            return LinkResult.CONFIRM_SENT;
        }, login);

        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    @Test
    void pingWithKeyAnswersOk() throws Exception {
        HttpResponse<String> response = ping(KEY);

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"status\":\"ok\""));
    }

    @Test
    void pingWithoutKeyIsUnauthorized() throws Exception {
        HttpResponse<String> response = client.send(
            HttpRequest.newBuilder(pingUri()).build(),
            HttpResponse.BodyHandlers.ofString());

        assertEquals(401, response.statusCode());
    }

    @Test
    void pingWithWrongKeyIsUnauthorized() throws Exception {
        assertEquals(401, ping("wrong").statusCode());
    }

    @Test
    void tooManyRequestsAreRejected() throws Exception {
        ping(KEY);
        ping(KEY);

        assertEquals(429, ping(KEY).statusCode());
    }

    @Test
    void linkPassesFieldsAndReturnsResult() throws Exception {
        HttpResponse<String> response = link(KEY, "{\"code\":\"k7m2qx\",\"uuid\":\"" + STEVE + "\",\"nick\":\" Steve \"}");

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"result\":\"CONFIRM_SENT\""));
        assertEquals("k7m2qx", lastCode);
        assertEquals(UUID.fromString(STEVE), lastPlayer);
        assertEquals("Steve", lastNick);
    }

    @Test
    void linkWithoutKeyIsUnauthorized() throws Exception {
        assertEquals(401, link("wrong", "{}").statusCode());
        assertEquals(null, lastCode);
    }

    @Test
    void brokenJsonIsBadRequest() throws Exception {
        assertEquals(400, link(KEY, "{не json").statusCode());
    }

    @Test
    void missingFieldIsBadRequest() throws Exception {
        assertEquals(400, link(KEY, "{\"code\":\"K7M2QX\",\"uuid\":\"" + STEVE + "\"}").statusCode());
    }

    @Test
    void badUuidIsBadRequest() throws Exception {
        assertEquals(400, link(KEY, "{\"code\":\"K7M2QX\",\"uuid\":\"steve\",\"nick\":\"Steve\"}").statusCode());
    }

    @Test
    void linkNeedsPost() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(linkUri())
            .header(BotApi.KEY_HEADER, KEY)
            .build();

        assertEquals(405, client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    private HttpResponse<String> link(String key, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(linkUri())
            .header(BotApi.KEY_HEADER, key)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI linkUri() {
        return URI.create("http://127.0.0.1:" + server.port() + BotApi.LINK_PATH);
    }

    private HttpResponse<String> ping(String key) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(pingUri())
            .header(BotApi.KEY_HEADER, key)
            .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI pingUri() {
        return URI.create("http://127.0.0.1:" + server.port() + BotApi.PING_PATH);
    }

    private HttpResponse<String> loginPost(String body) throws Exception {
        var request = HttpRequest.newBuilder(
                pingUri().resolve(BotApi.LOGIN_PATH))
            .header(BotApi.KEY_HEADER, KEY)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();

        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private String loginBody(String uuid, String ip, int order) {
        return """
        {"uuid":"%s","ip":"%s","attemptOrder":%d}
        """.formatted(uuid, ip, order);
    }

    @Test
    void loginRequiresPost() throws Exception {
        var request = HttpRequest.newBuilder(
                pingUri().resolve(BotApi.LOGIN_PATH))
            .header(BotApi.KEY_HEADER, KEY)
            .GET()
            .build();

        assertEquals(405, client.send(request,
            HttpResponse.BodyHandlers.ofString()).statusCode());
    }

    @Test
    void loginRejectsOversizedBody() throws Exception {
        String body = "x".repeat((int) ApiServer.MAX_BODY_BYTES + 1);

        assertEquals(413, loginPost(body).statusCode());
    }

    @Test
    void loginRejectsInvalidUuidAndIp() throws Exception {
        assertEquals(400,
            loginPost(loginBody("1-2-3-4-5", "127.0.0.1", 1)).statusCode());

        assertEquals(400,
            loginPost(loginBody(STEVE, "bad-ip", 1)).statusCode());
    }

    @Test
    void loginRejectsZeroOrderAndBrokenJson() throws Exception {
        assertEquals(400,
            loginPost(loginBody(STEVE, "127.0.0.1", 0)).statusCode());

        assertEquals(400, loginPost("{").statusCode());
    }

    @Test
    void loginHidesStorageFailure() throws Exception {
        server.stop();

        startWithLinks(new InMemoryLinkRepository() {
            @Override
            public Optional<AccountLink> findByPlayer(UUID id) {
                throw new IllegalStateException("private details");
            }
        });

        var response = loginPost(loginBody(STEVE, "127.0.0.1", 1));

        assertEquals(500, response.statusCode());
        assertTrue(response.body().contains("internal error"));
        assertFalse(response.body().contains("private details"));
    }
}
