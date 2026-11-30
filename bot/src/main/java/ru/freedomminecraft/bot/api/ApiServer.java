package ru.freedomminecraft.bot.api;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import ru.freedomminecraft.common.api.BotApi;
import ru.freedomminecraft.common.api.ErrorResponse;
import ru.freedomminecraft.common.api.PingResponse;

public final class ApiServer {

    private static final Logger log = LoggerFactory.getLogger(ApiServer.class);

    public static final int THREADS = 4;
    public static final long MAX_BODY_BYTES = 16 * 1024;

    private final HttpServer server;
    private final ExecutorService executor;
    private final ApiKeyCheck keyCheck;
    private final RateLimiter rateLimiter;
    private final ObjectMapper json = new ObjectMapper();

    public ApiServer(int port, ApiKeyCheck keyCheck, RateLimiter rateLimiter) throws IOException {
        this.keyCheck = keyCheck;
        this.rateLimiter = rateLimiter;
        this.server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        this.executor = Executors.newFixedThreadPool(THREADS);
        server.setExecutor(executor);
        server.createContext(BotApi.PING_PATH, this::handlePing);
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
