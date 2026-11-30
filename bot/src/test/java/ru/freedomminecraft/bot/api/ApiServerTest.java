package ru.freedomminecraft.bot.api;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.common.api.BotApi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ApiServerTest {

    private static final String KEY = "test-key";

    private ApiServer server;
    private final HttpClient client = HttpClient.newHttpClient();

    @BeforeEach
    void startServer() throws IOException {
        RateLimiter limiter = new RateLimiter(2, Duration.ofMinutes(1), System::currentTimeMillis);
        server = new ApiServer(0, new ApiKeyCheck(KEY), limiter);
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

    private HttpResponse<String> ping(String key) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(pingUri())
            .header(BotApi.KEY_HEADER, key)
            .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private URI pingUri() {
        return URI.create("http://127.0.0.1:" + server.port() + BotApi.PING_PATH);
    }
}
