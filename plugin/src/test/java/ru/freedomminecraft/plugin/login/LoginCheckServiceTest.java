package ru.freedomminecraft.plugin.login;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.plugin.api.BotApiClient;

class LoginCheckServiceTest {
    private static final UUID PLAYER = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final String IP = "127.0.0.1";
    private static final long POLL_TICKS = 60;
    private static final long EXPIRY_TICKS = 2400;

    private final AtomicInteger statusRequests = new AtomicInteger();
    private final TestEnvironment environment = new TestEnvironment();
    private volatile Response login = new Response(200, "{\"result\":\"CONFIRM_SENT\",\"requestId\":\"check-1\"}");
    private volatile Response status = new Response(200, "{\"status\":\"PENDING\"}");
    private HttpServer server;
    private LoginCheckService service;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress(IP, 0), 0);
        server.createContext("/api/login", exchange -> {
            try (exchange) {
                Response response = switch (exchange.getRequestURI().getPath()) {
                    case "/api/login" -> login;
                    case "/api/login/status" -> {
                        statusRequests.incrementAndGet();
                        yield status;
                    }
                    default -> new Response(404, "{}");
                };
                byte[] body = response.body().getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(response.code(), body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        URI uri = URI.create("http://" + IP + ":" + server.getAddress().getPort());
        service = new LoginCheckService(environment,
            new BotApiClient(uri, "test-key", Duration.ofSeconds(2), environment.logger()));
    }

    @AfterEach
    void stop() {
        service.clear();
        server.stop(0);
    }

    @Test
    void knownIpAndUnlinkedPlayersAreReleasedWithoutPolling() throws Exception {
        for (String result : List.of("KNOWN_IP", "NOT_LINKED")) {
            login = new Response(200, "{\"result\":\"" + result + "\"}");
            begin();
            assertReleased();
        }
    }

    @Test
    void pendingKeepsPlayerFrozenAndConfirmationCancelsTimers() throws Exception {
        begin();
        assertTrue(service.isFrozen(PLAYER));
        assertEquals(1, environment.messages.size());
        poll();
        assertTrue(service.isFrozen(PLAYER));

        setStatus("CONFIRMED");
        poll();

        assertReleased();
        assertEquals(2, environment.messages.size());
    }

    @Test
    void deniedAndExpiredKickThePlayerAndCancelTimers() throws Exception {
        for (String result : List.of("DENIED", "EXPIRED")) {
            setStatus(result);
            begin();
            poll();
            assertRejected();
            environment.kicks.clear();
        }
    }

    @Test
    void waitingTimesOutEvenWithoutAReplyFromTheBot() throws Exception {
        begin();
        environment.runTimer(EXPIRY_TICKS);
        assertTrue(service.isFrozen(PLAYER));
        environment.takeCallback().run();

        assertRejected();
    }

    @Test
    void deadlinePollHonorsConfirmationAfterLastPendingReply() throws Exception {
        begin();
        poll();
        setStatus("CONFIRMED");

        environment.runTimer(EXPIRY_TICKS);
        assertTrue(service.isFrozen(PLAYER));
        environment.takeCallback().run();

        assertReleased();
    }

    @Test
    void pendingReplyAlreadyInFlightCannotOverrideDeadlinePoll() throws Exception {
        begin();
        environment.runTimer(POLL_TICKS);
        Runnable pendingReply = environment.takeCallback();

        setStatus("CONFIRMED");
        environment.runTimer(EXPIRY_TICKS);
        pendingReply.run();
        assertTrue(environment.timers.isEmpty());

        environment.takeCallback().run();
        assertReleased();
    }

    @Test
    void queuedConfirmationSurvivesDeadlineEvenIfBotIsNowUnavailable() throws Exception {
        begin();
        setStatus("CONFIRMED");
        environment.runTimer(POLL_TICKS);
        Runnable confirmation = environment.takeCallback();

        status = new Response(503, "{}");
        environment.runTimer(EXPIRY_TICKS);
        assertTrue(service.isFrozen(PLAYER));
        confirmation.run();

        assertReleased();
        assertNull(environment.callbacks.poll(300, TimeUnit.MILLISECONDS));
        assertEquals(1, statusRequests.get());
    }

    @Test
    void queuedDenialSurvivesDeadlineAfterTwoTemporaryFailures() throws Exception {
        begin();
        status = new Response(503, "{}");
        poll();
        poll();

        setStatus("DENIED");
        environment.runTimer(POLL_TICKS);
        Runnable denial = environment.takeCallback();

        status = new Response(503, "{}");
        environment.runTimer(EXPIRY_TICKS);
        denial.run();

        assertRejected();
        assertNull(environment.callbacks.poll(300, TimeUnit.MILLISECONDS));
        assertEquals(3, statusRequests.get());
    }

    @Test
    void twoTemporaryFailuresAcrossDeadlineDoNotAllowEntry() throws Exception {
        failPollAcrossDeadline(0);

        assertRejected();
    }

    @Test
    void thirdTemporaryFailureAcrossDeadlineAllowsEntry() throws Exception {
        failPollAcrossDeadline(1);

        assertReleased();
    }

    private void failPollAcrossDeadline(int failuresBeforeLastPoll) throws Exception {
        begin();
        status = new Response(503, "{}");
        for (int i = 0; i < failuresBeforeLastPoll; i++) {
            poll();
        }

        environment.runTimer(POLL_TICKS);
        Runnable failedPoll = environment.takeCallback();
        environment.runTimer(EXPIRY_TICKS);
        assertTrue(service.isFrozen(PLAYER));
        assertEquals(failuresBeforeLastPoll + 1, statusRequests.get());

        failedPoll.run();
        Runnable failedFinalPoll = environment.takeCallback();
        assertTrue(service.isFrozen(PLAYER));
        assertTrue(environment.kicks.isEmpty());
        assertEquals(failuresBeforeLastPoll + 2, statusRequests.get());

        failedFinalPoll.run();
    }

    @Test
    void cancelledKickKeepsPlayerFrozenUntilQuit() throws Exception {
        begin();
        setStatus("DENIED");
        poll();

        assertRejected();
        service.end(PLAYER);

        assertFalse(service.isFrozen(PLAYER));
        assertTrue(environment.timers.isEmpty());
    }

    @Test
    void temporaryLoginFailureAllowsEntry() throws Exception {
        login = new Response(503, "{}");
        begin();

        assertReleased();
    }

    @Test
    void authorizationFailureRejectsInsteadOfAllowingEntry() throws Exception {
        login = new Response(401, "{}");
        begin();

        assertRejected();
    }

    @Test
    void pollFailuresMustBeConsecutive() throws Exception {
        begin();
        status = new Response(503, "{}");
        poll();
        poll();
        assertTrue(service.isFrozen(PLAYER));

        setStatus("PENDING");
        poll();

        status = new Response(503, "{}");
        poll();
        assertTrue(service.isFrozen(PLAYER));
        poll();
        assertTrue(service.isFrozen(PLAYER));
        poll();

        assertReleased();
    }

    @Test
    void authorizationFailureDuringPollRejectsImmediately() throws Exception {
        begin();
        status = new Response(401, "{}");
        poll();

        assertRejected();
    }

    @Test
    void quittingCancelsScheduledWork() throws Exception {
        begin();
        service.end(PLAYER);

        assertReleased();
    }

    @Test
    void clearingServiceCancelsScheduledWork() throws Exception {
        begin();
        service.clear();

        assertReleased();
    }

    @Test
    void oldConfirmationCannotReleaseTheNewSession() throws Exception {
        begin();
        setStatus("CONFIRMED");
        environment.runTimer(POLL_TICKS);
        Runnable oldReply = environment.takeCallback();

        service.end(PLAYER);
        service.begin(PLAYER, IP);
        oldReply.run();

        assertTrue(service.isFrozen(PLAYER));
        assertEquals(1, environment.messages.size());
        environment.takeCallback().run();
        assertTrue(service.isFrozen(PLAYER));
        assertEquals(2, environment.messages.size());
    }

    private void begin() throws Exception {
        service.begin(PLAYER, IP);
        assertTrue(service.isFrozen(PLAYER));
        environment.takeCallback().run();
    }

    private void poll() throws Exception {
        environment.runTimer(POLL_TICKS);
        environment.takeCallback().run();
    }

    private void setStatus(String value) {
        status = new Response(200, "{\"status\":\"" + value + "\"}");
    }

    private void assertReleased() {
        assertFalse(service.isFrozen(PLAYER));
        assertTrue(environment.kicks.isEmpty());
        assertTrue(environment.timers.isEmpty());
    }

    private void assertRejected() {
        assertTrue(service.isFrozen(PLAYER));
        assertEquals(1, environment.kicks.size());
        assertTrue(environment.timers.isEmpty());
    }

    private record Response(int code, String body) {}
    private record Timer(Runnable action, long ticks) {}

    private static final class TestEnvironment implements LoginCheckService.Environment {
        private final LinkedBlockingQueue<Runnable> callbacks = new LinkedBlockingQueue<>();
        private final List<Timer> timers = new ArrayList<>();
        private final List<String> messages = new ArrayList<>();
        private final List<String> kicks = new ArrayList<>();

        @Override public void execute(Runnable action) { callbacks.add(action); }
        @Override public boolean isOnline(UUID playerId) { return true; }
        @Override public void message(UUID playerId, String message) { messages.add(message); }
        @Override public void kick(UUID playerId, String message) { kicks.add(message); }
        @Override public Logger logger() { return Logger.getLogger("LoginCheckServiceTest"); }

        @Override
        public Runnable schedule(Runnable action, long ticks) {
            Timer timer = new Timer(action, ticks);
            timers.add(timer);
            return () -> timers.remove(timer);
        }

        Runnable takeCallback() throws InterruptedException {
            return assertNotNullCallback(callbacks.poll(5, TimeUnit.SECONDS));
        }

        private Runnable assertNotNullCallback(Runnable callback) {
            assertNotNull(callback, "HTTP completion was not scheduled on Paper's thread");
            return callback;
        }

        void runTimer(long ticks) {
            Timer timer = timers.stream().filter(it -> it.ticks() == ticks).findFirst().orElseThrow();
            timers.remove(timer);
            timer.action().run();
        }
    }
}
