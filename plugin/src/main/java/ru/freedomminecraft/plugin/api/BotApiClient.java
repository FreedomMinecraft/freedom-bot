package ru.freedomminecraft.plugin.api;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import java.util.UUID;

import com.google.gson.Gson;

import ru.freedomminecraft.common.api.link.LinkRequest;
import ru.freedomminecraft.common.api.link.LinkResponse;
import ru.freedomminecraft.common.api.BotApi;

public final class BotApiClient {

    private final HttpClient http;
    private final URI pingUri;
    private final URI linkUri;
    private final Gson gson = new Gson();
    private final String apiKey;
    private final Duration timeout;
    private final Logger log;

    public BotApiClient(URI botUrl, String apiKey, Duration timeout, Logger log) {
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
}
