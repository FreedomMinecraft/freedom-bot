package ru.freedomminecraft.plugin.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.common.api.BotApi;

class BotApiClientTest {

    private static final String KEY = "test-key";
    private static final Duration TIMEOUT = Duration.ofSeconds(2);
    private static final Logger LOG = Logger.getLogger(BotApiClientTest.class.getName());

    /** Поддельный бот: отвечает кодом status, если ключ верный, иначе 401. */
    private HttpServer fakeBot;
    private volatile int status;
    private volatile long delayMillis;

    @BeforeEach
    void startFakeBot() throws IOException {
        status = 200;
        delayMillis = 0;
        fakeBot = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        fakeBot.createContext(BotApi.PING_PATH, exchange -> {
            try (exchange) {
                Thread.sleep(delayMillis);
                boolean keyOk = KEY.equals(exchange.getRequestHeaders().getFirst(BotApi.KEY_HEADER));
                exchange.sendResponseHeaders(keyOk ? status : 401, -1);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });
        fakeBot.start();
    }

    @AfterEach
    void stopFakeBot() {
        fakeBot.stop(0);
    }

    @Test
    void okWhenBotAnswers() throws Exception {
        assertEquals(PingResult.OK, ping(client(KEY)));
    }

    @Test
    void unauthorizedWithWrongKey() throws Exception {
        assertEquals(PingResult.UNAUTHORIZED, ping(client("wrong-key")));
    }

    @Test
    void tooManyRequestsWhenBotSays429() throws Exception {
        status = 429;
        assertEquals(PingResult.TOO_MANY_REQUESTS, ping(client(KEY)));
    }

    @Test
    void unavailableWhenBotIsDown() throws Exception {
        BotApiClient client = client(KEY);
        fakeBot.stop(0);
        assertEquals(PingResult.UNAVAILABLE, ping(client));
    }

    @Test
    void unavailableWhenBotIsTooSlow() throws Exception {
        delayMillis = 1500;
        BotApiClient client = new BotApiClient(fakeBotUrl(), KEY, Duration.ofMillis(200), LOG);
        assertEquals(PingResult.UNAVAILABLE, ping(client));
    }

    @Test
    void rejectsBlankKey() {
        assertThrows(IllegalArgumentException.class,
            () -> new BotApiClient(fakeBotUrl(), " ", TIMEOUT, LOG));
    }

    @Test
    void rejectsUrlWithoutScheme() {
        assertThrows(IllegalArgumentException.class,
            () -> new BotApiClient(URI.create("bot.bothost.tech"), KEY, TIMEOUT, LOG));
    }

    private BotApiClient client(String key) {
        return new BotApiClient(fakeBotUrl(), key, TIMEOUT, LOG);
    }

    private URI fakeBotUrl() {
        return URI.create("http://127.0.0.1:" + fakeBot.getAddress().getPort());
    }

    private static PingResult ping(BotApiClient client) throws Exception {
        return client.ping().get(5, TimeUnit.SECONDS);
    }
}
