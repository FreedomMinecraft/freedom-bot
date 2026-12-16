package ru.freedomminecraft.plugin.api;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;
import java.util.UUID;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

import ru.freedomminecraft.common.api.login.LoginRequest;
import ru.freedomminecraft.common.api.login.LoginResponse;
import ru.freedomminecraft.common.api.login.LoginResult;
import ru.freedomminecraft.common.api.login.status.LoginStatusRequest;
import ru.freedomminecraft.common.api.login.status.LoginStatusResponse;
import ru.freedomminecraft.common.api.link.LinkRequest;
import ru.freedomminecraft.common.api.link.LinkResponse;
import ru.freedomminecraft.common.api.BotApi;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest;

public final class BotApiClient {

    private static final java.util.concurrent.atomic.AtomicLong LAST_ORDER =
        new java.util.concurrent.atomic.AtomicLong();

    private final java.util.function.LongSupplier nextOrder;
    private final HttpClient http;
    private final URI pingUri;
    private final URI linkUri;
    private final URI loginUri;
    private final URI loginStatusUri;
    private final URI racesUri;
    private final URI clansUri;
    private final Gson gson = new Gson();
    private final String apiKey;
    private final Duration timeout;
    private final Logger log;

    public BotApiClient(URI botUrl, String apiKey, Duration timeout, Logger log) {
        this(botUrl, apiKey, timeout, log,
            () -> LAST_ORDER.updateAndGet(last -> Math.max(System.currentTimeMillis() * 1000L, last + 1)));
    }

    public BotApiClient(URI botUrl, String apiKey, Duration timeout, Logger log,
                        java.util.function.LongSupplier nextOrder) {
        this.nextOrder = java.util.Objects.requireNonNull(nextOrder);
        String scheme = botUrl.getScheme();
        if (!"https".equals(scheme) && !"http".equals(scheme)) {
            throw new IllegalArgumentException(
                "Адрес бота должен начинаться с https:// или http://, а не: " + botUrl);
        }
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalArgumentException("Не задан ключ API");
        }
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("Таймаут должен быть больше нуля, а не: " + timeout);
        }
        this.pingUri = botUrl.resolve(BotApi.PING_PATH);
        this.linkUri = botUrl.resolve(BotApi.LINK_PATH);
        this.loginUri = botUrl.resolve(BotApi.LOGIN_PATH);
        this.loginStatusUri = botUrl.resolve(BotApi.LOGIN_STATUS_PATH);
        this.racesUri = botUrl.resolve(BotApi.RACE_SNAPSHOT_PATH);
        this.clansUri = botUrl.resolve(BotApi.CLAN_SNAPSHOT_PATH);
        this.apiKey = apiKey.strip();
        this.timeout = timeout;
        this.log = log;
        this.http = HttpClient.newBuilder()
            .connectTimeout(timeout)
            .build();
    }

    public CompletableFuture<PingResult> ping() {
        HttpRequest request = HttpRequest.newBuilder(pingUri)
            .header(BotApi.KEY_HEADER, apiKey)
            .timeout(timeout)
            .GET()
            .build();
        return http.sendAsync(request, HttpResponse.BodyHandlers.discarding())
            .thenApply(response -> PingResult.fromStatus(response.statusCode()))
            .exceptionally(error -> {
                log.warning("Нет связи с ботом: " + error);
                return PingResult.UNAVAILABLE;
            });
    }

    public CompletableFuture<LinkReply> link(String code, UUID player, String nick) {
        String body = gson.toJson(new LinkRequest(code, player.toString(), nick));

        HttpRequest request = HttpRequest.newBuilder(linkUri)
            .header(BotApi.KEY_HEADER, apiKey)
            .header("Content-Type", "application/json")
            .timeout(timeout)
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();

        return http.sendAsync(request, HttpResponse.BodyHandlers.ofString())
            .thenApply(this::toLinkReply)
            .exceptionally(error -> {
                log.warning("Не удалось отправить код привязки: " + error);
                return LinkReply.UNAVAILABLE;
            });
    }

    public CompletableFuture<LoginResponse> login(UUID playerId, String ip) {
        long order;
        try {
            order = nextOrder.getAsLong();
        } catch (IllegalStateException error) {
            return CompletableFuture.failedFuture(
                new LoginApiException("Не удалось сохранить номер попытки входа", false, error));
        }
        LoginRequest body = new LoginRequest(playerId.toString(), ip, order);

        return postLoginRequest(loginUri, body, LoginResponse.class)
            .thenApply(response -> {
                if (response.result() == null) {
                    throw new LoginApiException("В ответе на вход отсутствует result", false);
                }
                if (response.result() == LoginResult.CONFIRM_SENT
                    && (response.requestId() == null || response.requestId().isBlank())) {
                    throw new LoginApiException("В ответе CONFIRM_SENT отсутствует requestId", false);
                }
                return response;
            });
    }

    public CompletableFuture<LoginStatusResponse> loginStatus(UUID playerId, String requestId) {
        LoginStatusRequest body = new LoginStatusRequest(playerId.toString(), requestId);

        return postLoginRequest(loginStatusUri, body, LoginStatusResponse.class)
            .thenApply(response -> {
                if (response.status() == null) {
                    throw new LoginApiException("В ответе на опрос отсутствует status", false);
                }
                return response;
            });
    }

    private LinkReply toLinkReply(HttpResponse<String> response) {
        int status = response.statusCode();
        if (status != 200) {
            log.warning("Бот ответил на привязку кодом " + status);
            return status == 429 ? LinkReply.BUSY : LinkReply.UNAVAILABLE;
        }
        LinkResponse parsed = gson.fromJson(response.body(), LinkResponse.class);
        if (parsed == null || parsed.result() == null) {
            log.warning("Непонятный ответ бота на привязку: " + response.body());
            return LinkReply.UNAVAILABLE;
        }
        return LinkReply.from(parsed.result());
    }

    private <T> CompletableFuture<T> postLoginRequest(URI uri, Object body, Class<T> responseType) {
        return sendPost(uri, body, HttpResponse.BodyHandlers.ofString())
            .exceptionally(error -> {
                throw new LoginApiException("Не удалось связаться с ботом", true, error);})
            .thenApply(response -> {
                int status = response.statusCode();
                if (status != 200) {
                    boolean temporarilyUnavailable = status == 429 || (status >= 500 && status < 600);
                    throw new LoginApiException(
                        "Бот ответил на " + uri.getPath() + " кодом HTTP " + status,
                        temporarilyUnavailable
                    );
                }

                try {
                    T parsed = gson.fromJson(response.body(), responseType);
                    if (parsed == null) {
                        throw new LoginApiException("Бот вернул пустой JSON-ответ", false);
                    }
                    return parsed;
                } catch (JsonParseException error) {
                    throw new LoginApiException("Бот вернул некорректный JSON", false, error);
                }
            });
    }

    public static final class LoginApiException extends RuntimeException {
        private final boolean temporarilyUnavailable;

        private LoginApiException(String message, boolean temporarilyUnavailable) {
            this(message, temporarilyUnavailable, null);
        }

        private LoginApiException(
            String message, boolean temporarilyUnavailable, Throwable cause
        ) {
            super(message, cause);
            this.temporarilyUnavailable = temporarilyUnavailable;
        }

        public boolean isTemporarilyUnavailable() {
            return temporarilyUnavailable;
        }
    }

    public CompletableFuture<Void> publishRaces(RaceSnapshotRequest snapshot) {
        return publishSnapshot(racesUri, snapshot);
    }

    public CompletableFuture<Void> publishClans(ClanSnapshotRequest snapshot) {
        return publishSnapshot(clansUri, snapshot);
    }

    private CompletableFuture<Void> publishSnapshot(URI uri, Object snapshot) {
        return sendPost(uri, snapshot, HttpResponse.BodyHandlers.discarding())
            .thenAccept(response -> {
                if (response.statusCode() != 204) {
                    throw new IllegalStateException(
                        "Бот ответил на " + uri.getPath() + " кодом HTTP " + response.statusCode());
                }
            });
    }

    private <T> CompletableFuture<HttpResponse<T>> sendPost(
        URI uri, Object body, HttpResponse.BodyHandler<T> bodyHandler
    ) {
        Duration requestTimeout = uri.equals(racesUri) || uri.equals(clansUri)
            ? Duration.ofSeconds(15)
            : timeout;

        HttpRequest request = HttpRequest.newBuilder(uri)
            .header(BotApi.KEY_HEADER, apiKey)
            .header("Content-Type", "application/json")
            .timeout(requestTimeout)
            .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(body)))
            .build();

        CompletableFuture<HttpResponse<T>> exchange = http.sendAsync(request, bodyHandler);
        return exchange.copy()
            .orTimeout(requestTimeout.toNanos(), TimeUnit.NANOSECONDS)
            .whenComplete((response, error) -> {
                if (error != null) {
                    exchange.cancel(true);
                }
            });
    }
}
