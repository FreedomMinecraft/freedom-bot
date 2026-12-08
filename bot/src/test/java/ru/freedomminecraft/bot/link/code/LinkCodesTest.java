package ru.freedomminecraft.bot.link.code;

import java.time.Duration;
import java.time.Instant;
import java.util.Random;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.freedomminecraft.bot.testutil.MutableClock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LinkCodesTest {
    private static final long ALICE = 1L;
    private static final long BOB = 2L;
    private static final Instant START = Instant.parse("2026-12-07T18:00:00Z");

    private MutableClock clock;
    private LinkCodes codes;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(START);
        codes = new LinkCodes(new InMemoryLinkCodeRepository(),
            new LinkCodeGenerator(new Random(7)), clock);
    }

    @Test
    void issuedCodeLivesTenMinutes() {
        PendingCode pending = codes.issue(ALICE);
        assertEquals(START.plus(LinkCodes.LIFETIME), pending.expiresAt());

        clock.advance(Duration.ofMinutes(9).plusSeconds(59));
        assertTrue(codes.findActive(pending.code()).isPresent());

        clock.advance(Duration.ofSeconds(1));
        assertTrue(codes.findActive(pending.code()).isEmpty());
    }

    @Test
    void newIssueReplacesOldCode() {
        LinkCode first = codes.issue(ALICE).code();
        LinkCode second = codes.issue(ALICE).code();

        assertNotEquals(first, second);
        assertTrue(codes.findActive(first).isEmpty());
        assertEquals(ALICE, codes.findActive(second).orElseThrow().userId());
    }

    @Test
    void discardRemovesCode() {
        LinkCode code = codes.issue(ALICE).code();
        codes.discard(ALICE);
        assertTrue(codes.findActive(code).isEmpty());
    }

    @Test
    void codeIsNotGivenToAnotherUser() {
        // одинаковое зерно — генераторы выдадут одинаковую последовательность
        InMemoryLinkCodeRepository repository = new InMemoryLinkCodeRepository();
        LinkCodes forAlice = new LinkCodes(repository, new LinkCodeGenerator(new Random(3)), clock);
        LinkCodes forBob = new LinkCodes(repository, new LinkCodeGenerator(new Random(3)), clock);

        LinkCode aliceCode = forAlice.issue(ALICE).code();
        LinkCode bobCode = forBob.issue(BOB).code();

        assertNotEquals(aliceCode, bobCode);
        assertEquals(ALICE, codes(repository).findActive(aliceCode).orElseThrow().userId());
    }

    private LinkCodes codes(LinkCodeRepository repository) {
        return new LinkCodes(repository, new LinkCodeGenerator(), clock);
    }
}
