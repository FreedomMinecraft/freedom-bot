package ru.freedomminecraft.plugin.api;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.common.api.BotApi;
import ru.freedomminecraft.common.api.link.LinkRequest;

class BotApiClientLinkTest {

    private static final String KEY = "test-key";
    private static final Duration TIMEOUT = Duration.ofSeconds(2);
    private static final Logger LOG = Logger.getLogger(BotApiClientLinkTest.class.getName());
    private static final UUID PLAYER = UUID.fromString("11111111-2222-3333-4444-555555555555");

    /** Поддельный бот: запоминает запрос и отвечает status + answer. */
    private HttpServer fakeBot;
    private volatile int status;
    private volatile String answer;
    private volatile String receivedMethod;
    private volatile String receivedBody;

    @BeforeEach
    void startFakeBot() throws IOException {
        status = 200;
        answer = "{\"result\":\"CONFIRM_SENT\"}";
        fakeBot = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fakeBot.createContext(BotApi.LINK_PATH, exchange -> {
            try (exchange) {
                receivedMethod = exchange.getRequestMethod();
                receivedBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                if (!KEY.equals(exchange.getRequestHeaders().getFirst(BotApi.KEY_HEADER))) {
                    exchange.sendResponseHeaders(401, -1);
                    return;
                }
                byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        fakeBot.start();
    }

    @AfterEach
    void stopFakeBot() {
        fakeBot.stop(0);
    }

    @Test
    void sendsCodeUuidAndNick() throws Exception {
        link(client(KEY));
        assertEquals("POST", receivedMethod);
        LinkRequest sent = new Gson().fromJson(receivedBody, LinkRequest.class);
        assertEquals(new LinkRequest("K7M2QX", PLAYER.toString(), "a_yukio"), sent);
    }

    @Test
    void confirmSent() throws Exception {
        assertEquals(LinkReply.CONFIRM_SENT, link(client(KEY)));
    }

    @Test
    void invalidCode() throws Exception {
        answer = "{\"result\":\"INVALID_CODE\"}";
        assertEquals(LinkReply.INVALID_CODE, link(client(KEY)));
    }

    @Test
    void tooManyRequestsIsBusy() throws Exception {
        status = 429;
        answer = "{}";
        assertEquals(LinkReply.BUSY, link(client(KEY)));
    }

    @Test
    void wrongKeyIsUnavailable() throws Exception {
        assertEquals(LinkReply.UNAVAILABLE, link(client("wrong-key")));
    }

    @Test
    void serverErrorIsUnavailable() throws Exception {
        status = 500;
        answer = "{}";
        assertEquals(LinkReply.UNAVAILABLE, link(client(KEY)));
    }

    @Test
    void garbageBodyIsUnavailable() throws Exception {
        answer = "это не json";
        assertEquals(LinkReply.UNAVAILABLE, link(client(KEY)));
    }

    @Test
    void unknownResultIsUnavailable() throws Exception {
        answer = "{\"result\":\"SOMETHING_NEW\"}";
        assertEquals(LinkReply.UNAVAILABLE, link(client(KEY)));
    }

    @Test
    void botDownIsUnavailable() throws Exception {
        BotApiClient client = client(KEY);
        fakeBot.stop(0);
        assertEquals(LinkReply.UNAVAILABLE, link(client));
    }

    private BotApiClient client(String key) {
        URI url = URI.create("http://127.0.0.1:" + fakeBot.getAddress().getPort());
        return new BotApiClient(url, key, TIMEOUT, LOG);
    }

    private LinkReply link(BotApiClient client) throws Exception {
        return client.link("K7M2QX", PLAYER, "a_yukio").get(5, TimeUnit.SECONDS);
    }
}
