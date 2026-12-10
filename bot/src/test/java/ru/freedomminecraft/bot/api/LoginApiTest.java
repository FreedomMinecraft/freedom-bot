package ru.freedomminecraft.bot.api;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.bot.callback.CallbackContext;
import ru.freedomminecraft.bot.link.account.AccountLink;
import ru.freedomminecraft.bot.link.account.InMemoryLinkRepository;
import ru.freedomminecraft.bot.privacy.InMemoryConsentRepository;
import ru.freedomminecraft.bot.reply.Reply;
import ru.freedomminecraft.bot.twofactor.InMemoryLoginAttemptRepository;
import ru.freedomminecraft.bot.twofactor.InMemoryTrustedIpRepository;
import ru.freedomminecraft.bot.twofactor.LoginConfirmation;
import ru.freedomminecraft.common.api.BotApi;
import ru.freedomminecraft.common.api.link.LinkResult;
import ru.freedomminecraft.common.api.login.LoginRequest;
import ru.freedomminecraft.common.api.login.LoginResponse;
import ru.freedomminecraft.common.api.login.LoginResult;
import ru.freedomminecraft.common.api.login.status.LoginStatus;
import ru.freedomminecraft.common.api.login.status.LoginStatusRequest;
import ru.freedomminecraft.common.api.login.status.LoginStatusResponse;

class LoginApiTest {
    private static final UUID PLAYER = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");
    private static final long USER = 200L;
    private static final String KEY = "test-key";

    private final ObjectMapper json = new ObjectMapper();
    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void loginAndStatusReferToTheSameAttemptAsTheTelegramButton() throws Exception {
        Clock clock = Clock.systemUTC();
        var links = new InMemoryLinkRepository();
        links.save(new AccountLink(USER, PLAYER, "Steve", clock.instant()));
        var consents = new InMemoryConsentRepository();
        consents.give(USER, clock.instant());
        var messages = new LinkedBlockingQueue<Reply>();
        var login = new LoginConfirmation(links, consents, new InMemoryTrustedIpRepository(),
            new InMemoryLoginAttemptRepository(), (chat, reply) -> messages.add(reply), clock);
        var limiter = new RateLimiter(30, Duration.ofMinutes(1), System::currentTimeMillis);
        var server = new ApiServer(0, new ApiKeyCheck(KEY), limiter,
            (code, uuid, nick) -> LinkResult.CONFIRM_SENT, login);

        server.start();
        try {
            LoginResponse first = requestLogin(server, PLAYER, "203.0.113.7");
            assertEquals(LoginResult.CONFIRM_SENT, first.result());
            assertNotNull(first.requestId());
            assertEquals(first, requestLogin(server, PLAYER, "203.0.113.7"));
            assertEquals(1, messages.size());

            long delayedOrder = ++nextOrder;
            LoginResponse second = requestLogin(server, PLAYER, "203.0.113.8");
            assertEquals(LoginResult.CONFIRM_SENT, second.result());
            assertNotNull(second.requestId());
            assertNotEquals(first.requestId(), second.requestId());
            var delayed = new LoginRequest(PLAYER.toString(), "203.0.113.7", delayedOrder);
            assertEquals(409, post(server, BotApi.LOGIN_PATH, json.writeValueAsString(delayed)).statusCode());
            assertEquals(2, messages.size());

            assertEquals(LoginStatus.EXPIRED, status(server, PLAYER, first.requestId()));
            assertEquals(LoginStatus.PENDING, status(server, PLAYER, second.requestId()));
            assertEquals(LoginStatus.EXPIRED, status(server, UUID.randomUUID(), second.requestId()));

            String button = messages.stream().skip(1).findFirst().orElseThrow()
                .keyboard().orElseThrow().rows().getFirst().getFirst().callbackData();
            assertEquals("login:yes:" + second.requestId(), button);
            login.handle(new CallbackContext(USER, USER, 300, button.substring("login:".length())));
            assertEquals(LoginStatus.CONFIRMED, status(server, PLAYER, second.requestId()));
            assertEquals(LoginStatus.EXPIRED, status(server, PLAYER, first.requestId()));

            assertEquals(new LoginResponse(LoginResult.KNOWN_IP, null),
                requestLogin(server, PLAYER, "203.0.113.8"));
            assertEquals(new LoginResponse(LoginResult.NOT_LINKED, null),
                requestLogin(server, UUID.randomUUID(), "203.0.113.8"));

            var missingId = post(server, BotApi.LOGIN_STATUS_PATH, "{\"uuid\":\"" + PLAYER + "\"}");
            assertEquals(400, missingId.statusCode());
        } finally {
            server.stop();
        }
    }

    private long nextOrder = 100;

    private LoginResponse requestLogin(ApiServer server, UUID player, String ip) throws Exception {
        var response = post(server, BotApi.LOGIN_PATH, json.writeValueAsString(new LoginRequest(player.toString(), ip, ++nextOrder)));
        assertEquals(200, response.statusCode());
        return json.readValue(response.body(), LoginResponse.class);
    }

    private LoginStatus status(ApiServer server, UUID player, String requestId) throws Exception {
        var body = new LoginStatusRequest(player.toString(), requestId);
        var response = post(server, BotApi.LOGIN_STATUS_PATH, json.writeValueAsString(body));
        assertEquals(200, response.statusCode());
        return json.readValue(response.body(), LoginStatusResponse.class).status();
    }

    private HttpResponse<String> post(ApiServer server, String path, String body) throws Exception {
        URI uri = URI.create("http://127.0.0.1:" + server.port() + path);
        var request = HttpRequest.newBuilder(uri)
            .timeout(Duration.ofSeconds(5))
            .header(BotApi.KEY_HEADER, KEY)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
