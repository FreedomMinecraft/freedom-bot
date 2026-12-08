package ru.freedomminecraft.bot.link.account;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class InMemoryLinkRepository implements LinkRepository{
    private final Map<Long, AccountLink> linksByUser = new HashMap<>();
    private final Map<UUID, AccountLink> linksByPlayer = new HashMap<>();

    @Override
    public synchronized void save(AccountLink link) {
        if (linksByUser.containsKey(link.userId())) {
            throw new IllegalStateException("Пользователь " + link.userId() + " уже привязан");
        }
        if (linksByPlayer.containsKey(link.playerId())) {
            throw new IllegalStateException("Игрок " + link.playerId() + " уже привязан");
        }
        linksByUser.put(link.userId(), link);
        linksByPlayer.put(link.playerId(), link);
    }

    @Override
    public synchronized Optional<AccountLink> findByUser(long userId) {
        return Optional.ofNullable(linksByUser.get(userId));
    }

    @Override
    public synchronized Optional<AccountLink> findByPlayer(UUID playerId) {
        return Optional.ofNullable(linksByPlayer.get(playerId));
    }

    @Override
    public synchronized boolean unlink(long userId) {
        AccountLink removed = linksByUser.remove(userId);
        if (removed == null) {
            return false;
        }
        linksByPlayer.remove(removed.playerId());
        return true;
    }
}
