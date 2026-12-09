package ru.freedomminecraft.bot.link.code;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class InMemoryLinkCodeRepository implements LinkCodeRepository{
    private final Map<LinkCode, PendingCode> byCode = new HashMap<>();
    private final Map<Long, PendingCode> byUser = new HashMap<>();

    @Override
    public synchronized void save(PendingCode pending) {
        deleteByUser(pending.userId());
        PendingCode sameCode = byCode.get(pending.code());
        if (sameCode != null) {
            deleteByUser(sameCode.userId());
        }
        byCode.put(pending.code(), pending);
        byUser.put(pending.userId(), pending);
    }

    @Override
    public synchronized Optional<PendingCode> findByCode(LinkCode code) {
        return Optional.ofNullable(byCode.get(code));
    }

    @Override
    public synchronized boolean deleteByUser(long userId) {
        PendingCode removed = byUser.remove(userId);
        if (removed == null) {
            return false;
        }
        byCode.remove(removed.code());
        return true;
    }
}
