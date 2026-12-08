package ru.freedomminecraft.bot.link.account;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public abstract class LinkRepositoryContractTest {
    private static final long ALICE = 1L;
    private static final long BOB = 2L;
    private static final UUID STEVE = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");
    private static final UUID ALEX = UUID.fromString("ec561538-f3fd-461d-aff5-086b22154bce");
    private static final Instant NOW = Instant.parse("2026-12-05T18:00:00Z");

    private LinkRepository repository;

    protected abstract LinkRepository createRepository() throws Exception;

    @BeforeEach
    void setUp() throws Exception {
        repository = createRepository();
    }

    private static AccountLink link(long userId, UUID playerId, String nick) {
        return new AccountLink(userId, playerId, nick, NOW);
    }

    @Test
    void newUserHasNoLink() {
        assertTrue(repository.findByUser(ALICE).isEmpty());
        assertTrue(repository.findByPlayer(STEVE).isEmpty());
    }

    @Test
    void savedLinkIsFoundByUser() {
        AccountLink link = link(ALICE, STEVE, "Steve");

        repository.save(link);

        assertEquals(Optional.of(link), repository.findByUser(ALICE));
    }

    @Test
    void savedLinkIsFoundByPlayer() {
        AccountLink link = link(ALICE, STEVE, "Steve");

        repository.save(link);

        assertEquals(Optional.of(link), repository.findByPlayer(STEVE));
    }

    @Test
    void userCannotLinkSecondAccount() {
        repository.save(link(ALICE, STEVE, "Steve"));

        assertThrows(IllegalStateException.class, () -> repository.save(link(ALICE, ALEX, "Alex")));
        assertTrue(repository.findByPlayer(ALEX).isEmpty());
    }

    @Test
    void accountCannotBeLinkedToSecondUser() {
        repository.save(link(ALICE, STEVE, "Steve"));

        assertThrows(IllegalStateException.class, () -> repository.save(link(BOB, STEVE, "Steve")));
        assertTrue(repository.findByUser(BOB).isEmpty());
    }

    @Test
    void unlinkRemovesLinkFromBothSides() {
        repository.save(link(ALICE, STEVE, "Steve"));

        assertTrue(repository.unlink(ALICE));

        assertTrue(repository.findByUser(ALICE).isEmpty());
        assertTrue(repository.findByPlayer(STEVE).isEmpty());
    }

    @Test
    void unlinkWithoutLinkReturnsFalse() {
        assertFalse(repository.unlink(ALICE));
    }

    @Test
    void unlinkDoesNotAffectOtherUsers() {
        repository.save(link(ALICE, STEVE, "Steve"));
        repository.save(link(BOB, ALEX, "Alex"));

        repository.unlink(ALICE);

        assertTrue(repository.findByUser(BOB).isPresent());
        assertTrue(repository.findByPlayer(ALEX).isPresent());
    }

    @Test
    void canLinkAgainAfterUnlink() {
        repository.save(link(ALICE, STEVE, "Steve"));
        repository.unlink(ALICE);

        repository.save(link(BOB, STEVE, "Steve"));

        assertEquals(BOB, repository.findByPlayer(STEVE).orElseThrow().userId());
    }
}
