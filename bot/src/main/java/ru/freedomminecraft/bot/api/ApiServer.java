package ru.freedomminecraft.bot.api;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.Optional;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ru.freedomminecraft.common.api.BotApi;
import ru.freedomminecraft.common.api.ErrorResponse;
import ru.freedomminecraft.common.api.ping.PingResponse;
import ru.freedomminecraft.bot.link.LinkRequestHandler;
import ru.freedomminecraft.common.api.link.LinkRequest;
import ru.freedomminecraft.common.api.link.LinkResponse;
import ru.freedomminecraft.common.api.link.LinkResult;

public final class ApiServer {

    private static final Logger log = LoggerFactory.getLogger(ApiServer.class);

    public static final int THREADS = 4;
    public static final long MAX_BODY_BYTES = 16 * 1024;
    public static final int MAX_NICK_LENGTH = 32;

    private final HttpServer server;
    private final ExecutorService executor;
    private final ApiKeyCheck keyCheck;
    private final RateLimiter rateLimiter;
    private final LinkRequestHandler linking;
    private final ObjectMapper json = new ObjectMapper();

    public ApiServer(int port, ApiKeyCheck keyCheck, RateLimiter rateLimiter, LinkRequestHandler linking) throws IOException {
        this.keyCheck = keyCheck;
        this.rateLimiter = rateLimiter;
        this.linking = linking;
        this.server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        this.executor = Executors.newFixedThreadPool(THREADS);
        server.setExecutor(executor);
        server.createContext(BotApi.PING_PATH, this::handlePing);
        server.createContext(BotApi.LINK_PATH, this::handleLink);
    }

    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(1);
        executor.shutdown();
    }

    public int port() {
        return server.getAddress().getPort();
    }

    private void handlePing(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!passesChecks(exchange)) {
                return;
            }
            if (!BotApi.PING_PATH.equals(exchange.getRequestURI().getPath())) {
                send(exchange, 404, new ErrorResponse("not found"));
                return;
            }
            if (!"GET".equals(exchange.getRequestMethod())) {
                send(exchange, 405, new ErrorResponse("method not allowed"));
                return;
            }
            send(exchange, 200, PingResponse.ok());
        } catch (RuntimeException e) {
            log.error("Ошибка при обработке запроса к API", e);
        }
    }

    private void handleLink(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!passesChecks(exchange)) {
                return;
            }
            if (!BotApi.LINK_PATH.equals(exchange.getRequestURI().getPath())) {
                send(exchange, 404, new ErrorResponse("not found"));
                return;
            }
            if (!"POST".equals(exchange.getRequestMethod())) {
                send(exchange, 405, new ErrorResponse("method not allowed"));
                return;
            }
            Optional<ValidLinkRequest> request = readLinkRequest(exchange);
            if (request.isEmpty()) {
                send(exchange, 400, new ErrorResponse("bad request"));
                return;
            }
            ValidLinkRequest valid = request.get();
            LinkResult result = linking.request(valid.code(), valid.playerId(), valid.nick());
            send(exchange, 200, new LinkResponse(result));
        } catch (RuntimeException e) {
            log.error("Ошибка при обработке запроса к API", e);
        }
    }

    private record ValidLinkRequest(String code, UUID playerId, String nick) {}

    private Optional<ValidLinkRequest> readLinkRequest(HttpExchange exchange) {
        try {
            byte[] body = exchange.getRequestBody().readNBytes((int) MAX_BODY_BYTES + 1);
            if (body.length > MAX_BODY_BYTES) {
                return Optional.empty();
            }
            LinkRequest request = json.readValue(body, LinkRequest.class);
            if (request == null || isBlank(request.code()) || isBlank(request.uuid()) || isBlank(request.nick())) {
                return Optional.empty();
            }
            String nick = request.nick().strip();
            if (nick.length() > MAX_NICK_LENGTH) {
                return Optional.empty();
            }
            UUID playerId = UUID.fromString(request.uuid().strip());
            return Optional.of(new ValidLinkRequest(request.code(), playerId, nick));
        } catch (IOException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static boolean isBlank(String text) {
        return text == null || text.isBlank();
    }

    private boolean passesChecks(HttpExchange exchange) throws IOException {
        String key = exchange.getRequestHeaders().getFirst(BotApi.KEY_HEADER);
        if (!keyCheck.matches(key)) {
            send(exchange, 401, new ErrorResponse("unauthorized"));
            return false;
        }
        if (!rateLimiter.tryAcquire()) {
            send(exchange, 429, new ErrorResponse("too many requests"));
            return false;
        }
        if (declaredBodySize(exchange) > MAX_BODY_BYTES) {
            send(exchange, 413, new ErrorResponse("request body too large"));
            return false;
        }
        return true;
    }

    private static long declaredBodySize(HttpExchange exchange) {
        String header = exchange.getRequestHeaders().getFirst("Content-Length");
        if (header == null) {
            return 0;
        }
        try {
            return Long.parseLong(header.strip());
        } catch (NumberFormatException e) {
            return Long.MAX_VALUE;
        }
    }

    private void send(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] bytes = json.writeValueAsBytes(body);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
