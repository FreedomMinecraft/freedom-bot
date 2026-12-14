package ru.freedomminecraft.bot.api;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.MapperFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ru.freedomminecraft.bot.guide.GuideSync;
import ru.freedomminecraft.bot.guide.InMemoryGuideRepository;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.BotApi;
import ru.freedomminecraft.common.api.ErrorResponse;
import ru.freedomminecraft.common.api.ping.PingResponse;
import ru.freedomminecraft.bot.link.LinkRequestHandler;
import ru.freedomminecraft.bot.twofactor.LoginConfirmation;
import ru.freedomminecraft.common.api.link.LinkRequest;
import ru.freedomminecraft.common.api.link.LinkResponse;
import ru.freedomminecraft.common.api.link.LinkResult;
import ru.freedomminecraft.common.api.login.LoginRequest;
import ru.freedomminecraft.common.api.login.status.LoginStatusRequest;
import ru.freedomminecraft.common.api.login.status.LoginStatusResponse;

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
    private final LoginConfirmation login;
    private final ObjectMapper json = new ObjectMapper();

    public ApiServer(int port, ApiKeyCheck keyCheck,
                     RateLimiter rateLimiter, LinkRequestHandler linking,
                     LoginConfirmation login) throws IOException {
        this(port, keyCheck, rateLimiter, linking, login,
            new GuideSync(new InMemoryGuideRepository()));
    }

    public ApiServer(int port, ApiKeyCheck keyCheck,
                     RateLimiter rateLimiter, LinkRequestHandler linking,
                     LoginConfirmation login, GuideSync guide) throws IOException {
        this.keyCheck = keyCheck;
        this.rateLimiter = rateLimiter;
        this.linking = linking;
        this.login = login;

        this.server = HttpServer.create(
            new InetSocketAddress("0.0.0.0", port), 0);
        this.executor = Executors.newFixedThreadPool(THREADS);

        server.setExecutor(executor);
        server.createContext(BotApi.PING_PATH, this::handlePing);
        server.createContext(BotApi.LINK_PATH, this::handleLink);
        server.createContext(BotApi.LOGIN_PATH, this::handleLogin);
        server.createContext(BotApi.LOGIN_STATUS_PATH, this::handleLoginStatus);
        server.createContext(BotApi.RACE_SNAPSHOT_PATH, e -> handleGuide(e,
            BotApi.RACE_SNAPSHOT_PATH, RaceSnapshotRequest.class, guide::save));
        server.createContext(BotApi.CLAN_SNAPSHOT_PATH, e -> handleGuide(e,
            BotApi.CLAN_SNAPSHOT_PATH, ClanSnapshotRequest.class, guide::save));
    }

    private static final int GUIDE_LIMIT = 1024 * 1024;
    private static final ObjectMapper GUIDE_JSON = JsonMapper.builder()
        .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
        .enable(DeserializationFeature.FAIL_ON_NULL_CREATOR_PROPERTIES)
        .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
        .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
        .disable(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
        .disable(MapperFeature.ALLOW_COERCION_OF_SCALARS)
        .build();

    private <T> void handleGuide(HttpExchange exchange, String path, Class<T> type,
                                 Consumer<T> save) throws IOException {
        try (exchange) {
            if (!checkPost(exchange, path, GUIDE_LIMIT)) return;
            byte[] body = exchange.getRequestBody().readNBytes(GUIDE_LIMIT + 1);
            if (body.length > GUIDE_LIMIT) {
                send(exchange, 413, new ErrorResponse("request body too large"));
                return;
            }
            try {
                T request = GUIDE_JSON.readValue(body, type);
                if (request == null) throw new IllegalArgumentException();
                save.accept(request);
            } catch (IOException | IllegalArgumentException e) {
                send(exchange, 400, new ErrorResponse("bad request"));
                return;
            } catch (RuntimeException e) {
                log.error("Ошибка сохранения данных путеводителя", e);
                send(exchange, 500, new ErrorResponse("internal error"));
                return;
            }
            exchange.sendResponseHeaders(204, -1);
        }
    }


    public void start() {
        server.start();
    }

    public void stop() {
        server.stop(1);
        executor.shutdown();
    }

    private boolean checkPost(HttpExchange exchange, String path) throws IOException{
        return checkPost(exchange, path, MAX_BODY_BYTES);
    }

    private boolean checkPost(HttpExchange exchange, String path, long limit) throws IOException {
        if (!passesChecks(exchange, limit)) {
            return false;
        }
        if (!path.equals(exchange.getRequestURI().getPath())) {
            send(exchange, 404, new ErrorResponse("not found"));
            return false;
        }
        if (!"POST".equals(exchange.getRequestMethod())) {
            send(exchange, 405, new ErrorResponse("method not allowed"));
            return false;
        }
        return true;
    }

    private <T> T readBody(HttpExchange exchange, Class<T> type) throws IOException {
        byte[] body = exchange.getRequestBody().readNBytes((int) MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            send(exchange, 413, new ErrorResponse("request body too large"));
            return null;
        }
        try {
            T value = json.readValue(body, type);
            if (value != null) {
                return value;
            }
        } catch (IOException e) {
            // Неверный JSON.
        }
        send(exchange, 400, new ErrorResponse("bad request"));
        return null;
    }

    private UUID parseUuid(String value) {
        if (isBlank(value)) {
            throw new IllegalArgumentException("empty uuid");
        }
        UUID id = UUID.fromString(value);
        if (!id.toString().equalsIgnoreCase(value)) {
            throw new IllegalArgumentException("invalid uuid");
        }
        return id;
    }

    private void handleLogin(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!checkPost(exchange, BotApi.LOGIN_PATH)) {
                return;
            }
            LoginRequest request = readBody(exchange, LoginRequest.class);
            if (request == null) {
                return;
            }
            UUID playerId;
            try {
                playerId = parseUuid(request.uuid());
                if (request.attemptOrder() <= 0 || isBlank(request.ip()) || request.ip().length() > 45
                    || !request.ip().matches("[0-9a-fA-F:.]+")) {
                    throw new IllegalArgumentException("invalid ip");
                }
            } catch (IllegalArgumentException e) {
                send(exchange, 400, new ErrorResponse("bad request"));
                return;
            }
            try {
                var result = login.requestWithId(playerId, request.ip(), request.attemptOrder());
                if (result.isEmpty()) {
                    send(exchange, 409, new ErrorResponse("stale login attempt"));
                    return;
                }
                send(exchange, 200, result.get());
            } catch (RuntimeException e) {
                log.error("Ошибка обработки входа", e);
                send(exchange, 500, new ErrorResponse("internal error"));
            }
        }
    }

    private void handleLoginStatus(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!checkPost(exchange, BotApi.LOGIN_STATUS_PATH)) {
                return;
            }
            LoginStatusRequest request = readBody(exchange, LoginStatusRequest.class);
            if (request == null) {
                return;
            }
            UUID playerId;
            UUID requestId;
            try {
                playerId = parseUuid(request.uuid());
                requestId = parseUuid(request.requestId());
            } catch (IllegalArgumentException e) {
                send(exchange, 400, new ErrorResponse("bad request"));
                return;
            }
            try {
                send(exchange, 200, new LoginStatusResponse(login.status(playerId, requestId)));
            } catch (RuntimeException e) {
                log.error("Ошибка проверки статуса входа", e);
                send(exchange, 500, new ErrorResponse("internal error"));
            }
        }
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
        return passesChecks(exchange, MAX_BODY_BYTES);
    }

    private boolean passesChecks(HttpExchange exchange, long limit) throws IOException {
        String key = exchange.getRequestHeaders().getFirst(BotApi.KEY_HEADER);
        if (!keyCheck.matches(key)) {
            send(exchange, 401, new ErrorResponse("unauthorized"));
            return false;
        }
        if (!rateLimiter.tryAcquire()) {
            send(exchange, 429, new ErrorResponse("too many requests"));
            return false;
        }
        if (declaredBodySize(exchange) > limit) {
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
