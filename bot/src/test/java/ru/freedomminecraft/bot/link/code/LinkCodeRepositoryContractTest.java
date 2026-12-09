package ru.freedomminecraft.bot.link.code;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public abstract class LinkCodeRepositoryContractTest {
    private static final long ALICE = 1L;
    private static final long BOB = 2L;
    private static final LinkCode FIRST = new LinkCode("AAAAAA");
    private static final LinkCode SECOND = new LinkCode("BBBBBB");
    private static final Instant EXPIRES = Instant.parse("2026-12-07T18:10:00Z");

    private LinkCodeRepository repository;

    protected abstract LinkCodeRepository createRepository() throws Exception;

    @BeforeEach
    void setUp() throws Exception {
        repository = createRepository();
    }

    @Test
    void unknownCodeIsNotFound() {
        assertTrue(repository.findByCode(FIRST).isEmpty());
    }

    @Test
    void savedCodeIsFound() {
        PendingCode pending = new PendingCode(FIRST, ALICE, EXPIRES);
        repository.save(pending);
        assertEquals(pending, repository.findByCode(FIRST).orElseThrow());
    }

    @Test
    void newCodeReplacesOldOne() {
        repository.save(new PendingCode(FIRST, ALICE, EXPIRES));
        repository.save(new PendingCode(SECOND, ALICE, EXPIRES));

        assertTrue(repository.findByCode(FIRST).isEmpty());
        assertTrue(repository.findByCode(SECOND).isPresent());
    }

    @Test
    void usersHaveSeparateCodes() {
        repository.save(new PendingCode(FIRST, ALICE, EXPIRES));
        repository.save(new PendingCode(SECOND, BOB, EXPIRES));

        assertEquals(ALICE, repository.findByCode(FIRST).orElseThrow().userId());
        assertEquals(BOB, repository.findByCode(SECOND).orElseThrow().userId());
    }

    @Test
    void deleteRemovesOnlyThatUsersCode() {
        repository.save(new PendingCode(FIRST, ALICE, EXPIRES));
        repository.save(new PendingCode(SECOND, BOB, EXPIRES));

        assertTrue(repository.deleteByUser(ALICE));
        assertTrue(repository.findByCode(FIRST).isEmpty());
        assertTrue(repository.findByCode(SECOND).isPresent());
    }

    @Test
    void deleteWithoutCodeReturnsFalse() {
        assertFalse(repository.deleteByUser(ALICE));
    }

    @Test
    void sameCodeForAnotherUserReplacesOldRecord() {
        repository.save(new PendingCode(FIRST, ALICE, EXPIRES));
        repository.save(new PendingCode(FIRST, BOB, EXPIRES));

        assertEquals(BOB, repository.findByCode(FIRST).orElseThrow().userId());
        assertFalse(repository.deleteByUser(ALICE));
        assertTrue(repository.findByCode(FIRST).isPresent());
    }
}
