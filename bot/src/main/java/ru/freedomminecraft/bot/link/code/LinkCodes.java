package ru.freedomminecraft.bot.link.code;

import java.time.Clock;
import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

public class LinkCodes {
    public static final Duration LIFETIME = Duration.ofMinutes(10);

    private final LinkCodeRepository repository;
    private final LinkCodeGenerator generator;
    private final Clock clock;

    public LinkCodes(LinkCodeRepository repository, LinkCodeGenerator generator, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.generator = Objects.requireNonNull(generator, "generator");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public PendingCode issue(long userId) {
        LinkCode code;
        do {
            code = generator.next();
        } while (isTakenByOther(code, userId));

        PendingCode pending = new PendingCode(code, userId, clock.instant().plus(LIFETIME));
        repository.save(pending);
        return pending;
    }

    /** Действующий код или пусто, если такого нет или истек */
    public Optional<PendingCode> findActive(LinkCode code) {
        return repository.findByCode(code)
            .filter(pending -> !pending.isExpired(clock.instant()));
    }

    /** Код использован или отменен */
    public void discard(long userId) {
        repository.deleteByUser(userId);
    }

    private boolean isTakenByOther(LinkCode code, long userId) {
        return findActive(code)
            .filter(pending -> pending.userId() != userId)
            .isPresent();
    }
}
