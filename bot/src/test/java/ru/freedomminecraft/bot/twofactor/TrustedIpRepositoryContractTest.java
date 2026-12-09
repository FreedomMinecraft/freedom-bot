package ru.freedomminecraft.bot.twofactor;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public abstract class TrustedIpRepositoryContractTest {
    private static final long ALICE = 1L;
    private static final long BOB = 2L;
    private static final UUID STEVE = UUID.fromString("8667ba71-b85a-4004-af54-457a9734eed7");
    private static final UUID ALEX = UUID.fromString("f84c6a79-092c-47c6-8ca6-320e7b648f04");
    private static final String IP = "192.0.2.10";
    private static final String OTHER_IP = "2001:db8:0:0:0:0:0:1";

    private TrustedIpRepository repository;

    protected abstract TrustedIpRepository createRepository() throws Exception;

    @BeforeEach
    void setUp() throws Exception {
        repository = createRepository();
    }

    @Test
    void newUserHasNoTrustedIps() {
        assertFalse(repository.isTrusted(ALICE, STEVE, IP));
        assertTrue(repository.findByUser(ALICE).isEmpty());
    }

    @Test
    void rememberMakesIpTrusted() {
        repository.remember(ALICE, STEVE, IP);

        assertTrue(repository.isTrusted(ALICE, STEVE, IP));
        assertFalse(repository.isTrusted(ALICE, STEVE, OTHER_IP));
    }

    @Test
    void trustIsIsolatedByBothAccounts() {
        repository.remember(ALICE, STEVE, IP);

        assertFalse(repository.isTrusted(BOB, STEVE, IP));
        assertFalse(repository.isTrusted(ALICE, ALEX, IP));
    }

    @Test
    void duplicatesAreNotStoredTwice() {
        repository.remember(ALICE, STEVE, IP);
        repository.remember(ALICE, STEVE, IP);
        repository.remember(ALICE, ALEX, IP);

        assertEquals(List.of(IP), repository.findByUser(ALICE));
    }

    @Test
    void listsAllUserIpsInOrder() {
        repository.remember(ALICE, STEVE, OTHER_IP);
        repository.remember(ALICE, STEVE, IP);
        repository.remember(BOB, STEVE, "192.0.2.20");

        assertEquals(List.of(IP, OTHER_IP), repository.findByUser(ALICE));
    }

    @Test
    void deleteRemovesAllUserIpsAndKeepsOtherUsers() {
        repository.remember(ALICE, STEVE, IP);
        repository.remember(ALICE, ALEX, OTHER_IP);
        repository.remember(BOB, STEVE, IP);

        repository.deleteByUser(ALICE);

        assertTrue(repository.findByUser(ALICE).isEmpty());
        assertFalse(repository.isTrusted(ALICE, STEVE, IP));
        assertFalse(repository.isTrusted(ALICE, ALEX, OTHER_IP));
        assertTrue(repository.isTrusted(BOB, STEVE, IP));
    }

    @Test
    void deletingUnknownUserIsSafe() {
        repository.deleteByUser(ALICE);

        assertTrue(repository.findByUser(ALICE).isEmpty());
    }

    @Test
    void blankIpIsRejected() {
        assertThrows(IllegalArgumentException.class,
            () -> repository.remember(ALICE, STEVE, " "));
        assertTrue(repository.findByUser(ALICE).isEmpty());
    }
}
