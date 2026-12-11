package ru.freedomminecraft.plugin.api;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.common.api.BotApi;
import ru.freedomminecraft.common.api.login.LoginRequest;
import ru.freedomminecraft.common.api.login.LoginResult;
import ru.freedomminecraft.common.api.login.status.LoginStatus;
import ru.freedomminecraft.common.api.login.status.LoginStatusRequest;

class BotApiClientLoginTest {
    private static final UUID PLAYER = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final String IP = "127.0.0.1";
    private static final String KEY = "local-key";
    private final Gson gson = new Gson();
    private volatile Response reply;
    private volatile Request received;
    private HttpServer server;
    private BotApiClient client;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(IP, 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                received = new Request(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                    exchange.getRequestHeaders().getFirst(BotApi.KEY_HEADER),
                    new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                Response response = reply;
                byte[] body = response.body().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(response.code(), body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        client = new BotApiClient(URI.create("http://" + IP + ":" + server.getAddress().getPort()),
            KEY, Duration.ofSeconds(2), Logger.getLogger(getClass().getName()));
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void restartedClientAdvancesPastPersistedOrdersRegardlessOfWallClock(
        @org.junit.jupiter.api.io.TempDir java.nio.file.Path directory) throws Exception {
        var file = directory.resolve("login-order.txt");
        var url = URI.create("http://" + IP + ":" + server.getAddress().getPort());
        var log = Logger.getLogger(getClass().getName());
        reply = new Response(200, "{\"result\":\"KNOWN_IP\"}");

        // Simulate SQLite containing a legacy number generated in the future (2100).
        long highestAtBot = java.time.Instant.parse("2100-01-01T00:00:00Z").toEpochMilli() * 1000L;
        var first = new BotApiClient(url, KEY, Duration.ofSeconds(2), log, PersistentRequestOrder.forLogin(file));
        first.login(PLAYER, IP).join();
        long issued = gson.fromJson(received.body(), LoginRequest.class).attemptOrder();
        assertTrue(issued > highestAtBot);
        long previouslyReserved = Long.parseLong(java.nio.file.Files.readString(file));

        var restarted = new BotApiClient(url, KEY, Duration.ofSeconds(2), log,PersistentRequestOrder.forLogin(file));
        restarted.login(PLAYER, IP).join();
        assertTrue(gson.fromJson(received.body(), LoginRequest.class).attemptOrder() > previouslyReserved);
    }

    @Test
    void invalidOrderFileStopsLoginBeforeSendingHttp(
        @org.junit.jupiter.api.io.TempDir java.nio.file.Path directory) throws Exception {
        var file = directory.resolve("login-order.txt");
        java.nio.file.Files.writeString(file, "corrupt");
        client = new BotApiClient(URI.create("http://" + IP + ":" + server.getAddress().getPort()),
            KEY, Duration.ofSeconds(2), Logger.getLogger(getClass().getName()), PersistentRequestOrder.forLogin(file));
        assertFalse(loginFailure().isTemporarilyUnavailable());
        assertNull(received);
    }

    @Test
    void sendsLoginRequestAndReceivesRequestId() {
        reply = new Response(200, "{\"result\":\"CONFIRM_SENT\",\"requestId\":\"check-1\"}");

        var response = client.login(PLAYER, IP).join();

        assertEquals(LoginResult.CONFIRM_SENT, response.result());
        assertEquals("check-1", response.requestId());
        assertRequest(BotApi.LOGIN_PATH);
        var sent = gson.fromJson(received.body(), LoginRequest.class);
        assertEquals(PLAYER.toString(), sent.uuid());
        assertEquals(IP, sent.ip());
        assertTrue(sent.attemptOrder() > 0);
        client.login(PLAYER, IP).join();
        assertTrue(gson.fromJson(received.body(), LoginRequest.class).attemptOrder() > sent.attemptOrder());
    }

    @Test
    void allowsLoginResultsWithoutARequestId() {
        for (LoginResult result : List.of(LoginResult.KNOWN_IP, LoginResult.NOT_LINKED)) {
            reply = new Response(200, "{\"result\":\"" + result + "\"}");
            var response = client.login(PLAYER, IP).join();
            assertEquals(result, response.result());
            assertNull(response.requestId());
        }
    }

    @Test
    void sendsStatusRequestAndDecodesAllStatuses() {
        for (LoginStatus status : LoginStatus.values()) {
            reply = new Response(200, "{\"status\":\"" + status + "\"}");
            assertEquals(status, client.loginStatus(PLAYER, "check-1").join().status());
            assertRequest(BotApi.LOGIN_STATUS_PATH);
            assertEquals(new LoginStatusRequest(PLAYER.toString(), "check-1"),
                gson.fromJson(received.body(), LoginStatusRequest.class));
        }
    }

    @Test
    void classifiesUnavailableAndInvalidHttpResponses() {
        for (int code : List.of(429, 500, 503)) {
            reply = new Response(code, "{}");
            assertTrue(loginFailure().isTemporarilyUnavailable(), "HTTP " + code);
        }
        for (int code : List.of(400, 401, 403, 404)) {
            reply = new Response(code, "{}");
            assertFalse(loginFailure().isTemporarilyUnavailable(), "HTTP " + code);
        }
    }

    @Test
    void refusesMalformedOrIncompleteSuccessfulResponses() {
        for (String json : List.of("not-json", "null", "{}", "{\"result\":\"CONFIRM_SENT\"}",
            "{\"result\":\"CONFIRM_SENT\",\"requestId\":\" \"}")) {
            reply = new Response(200, json);
            assertFalse(loginFailure().isTemporarilyUnavailable(), json);
        }

        reply = new Response(200, "{\"status\":\"UNKNOWN\"}");
        var failure = assertThrows(CompletionException.class, () -> client.loginStatus(PLAYER, "check-1").join());
        assertFalse(assertInstanceOf(BotApiClient.LoginApiException.class, failure.getCause())
            .isTemporarilyUnavailable());
    }

    @Test
    void classifiesConnectionFailureAsTemporary() {
        server.stop(0);
        assertTrue(loginFailure().isTemporarilyUnavailable());
    }

    @Test
    void classifiesRequestTimeoutAsTemporary() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        server.createContext(BotApi.LOGIN_PATH, exchange -> {
            try (exchange) {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            }
        });
        client = new BotApiClient(URI.create("http://" + IP + ":" + server.getAddress().getPort()),
            KEY, Duration.ofMillis(200), Logger.getLogger(getClass().getName()));
        try {
            var failure = loginFailure();
            assertTrue(failure.isTemporarilyUnavailable());
            Throwable cause = failure.getCause();
            if (cause instanceof CompletionException wrapped) {
                cause = wrapped.getCause();
            }
            assertTrue(cause instanceof java.net.http.HttpTimeoutException
                || cause instanceof java.util.concurrent.TimeoutException, () -> failure.toString());
        } finally {
            release.countDown();
        }
    }

    @Test
    void stalledBodyAfterHeadersIsATemporaryFailure() throws Exception {
        CountDownLatch headersSent = new CountDownLatch(1);
        CountDownLatch releaseBody = new CountDownLatch(1);
        server.createContext(BotApi.LOGIN_PATH, exchange -> {
            try (exchange) {
                exchange.getRequestBody().readAllBytes();
                exchange.sendResponseHeaders(200, 80);
                exchange.getResponseBody().write('{');
                exchange.getResponseBody().flush();
                headersSent.countDown();
                releaseBody.await(8, TimeUnit.SECONDS);
            } catch (InterruptedException error) {
                Thread.currentThread().interrupt();
            }
        });
        try {
            var pending = client.login(PLAYER, IP);
            assertTrue(headersSent.await(1, TimeUnit.SECONDS), "Server did not send response headers");
            var failure = assertThrows(java.util.concurrent.ExecutionException.class,
                () -> pending.get(4, TimeUnit.SECONDS));
            assertTrue(assertInstanceOf(BotApiClient.LoginApiException.class, failure.getCause())
                .isTemporarilyUnavailable());
        } finally {
            releaseBody.countDown();
        }
    }

    private void assertRequest(String path) {
        assertEquals("POST", received.method());
        assertEquals(path, received.path());
        assertEquals(KEY, received.key());
    }

    private BotApiClient.LoginApiException loginFailure() {
        var failure = assertThrows(CompletionException.class, () -> client.login(PLAYER, IP).join());
        return assertInstanceOf(BotApiClient.LoginApiException.class, failure.getCause());
    }

    private record Request(String method, String path, String key, String body) {}
    private record Response(int code, String body) {}
}
