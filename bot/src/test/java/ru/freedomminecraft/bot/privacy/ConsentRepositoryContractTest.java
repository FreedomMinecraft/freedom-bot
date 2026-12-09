package ru.freedomminecraft.bot.privacy;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public abstract class ConsentRepositoryContractTest {
    private static final long ALICE = 1L;
    private static final long BOB = 2L;
    private static final Instant NOW = Instant.parse("2026-12-08T10:00:00Z");

    private ConsentRepository repository;

    protected abstract ConsentRepository createRepository() throws Exception;

    @BeforeEach
    void setUp() throws Exception {
        repository = createRepository();
    }

    @Test
    void newUserHasNoConsent() {
        assertFalse(repository.hasConsent(ALICE));
    }

    @Test
    void giveSavesConsent() {
        repository.give(ALICE, NOW);

        assertTrue(repository.hasConsent(ALICE));
    }

    @Test
    void consentOfOneUserDoesNotAffectAnother() {
        repository.give(ALICE, NOW);

        assertFalse(repository.hasConsent(BOB));
    }

    @Test
    void givingTwiceKeepsConsent() {
        repository.give(ALICE, NOW);
        repository.give(ALICE, NOW.plusSeconds(60));

        assertTrue(repository.hasConsent(ALICE));
    }

    @Test
    void revokeRemovesConsent() {
        repository.give(ALICE, NOW);

        assertTrue(repository.revoke(ALICE));
        assertFalse(repository.hasConsent(ALICE));
    }

    @Test
    void revokeWithoutConsentReturnsFalse() {
        assertFalse(repository.revoke(ALICE));
    }
}
