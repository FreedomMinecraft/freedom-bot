package ru.freedomminecraft.bot.twofactor;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class InMemoryLoginAttemptRepository implements LoginAttemptRepository {
    private final Map<UUID, LoginAttempt> attempts = new HashMap<>();

    private record Order(long userId, long value) {}
    private final Map<UUID, Order> latest = new HashMap<>();

    @Override
    public synchronized boolean acceptOrder(UUID playerId, long userId, long order) {
        Order prior = latest.get(playerId);
        if (prior != null && order <= prior.value()) {
            return false;
        }
        latest.put(playerId, new Order(userId, order));
        return true;
    }

    @Override
    public synchronized Optional<LoginAttempt> findByPlayer(UUID playerId){
        return Optional.ofNullable(attempts.get(playerId));
    }

    @Override
    public synchronized Optional<LoginAttempt> findByRequest(UUID requestId){
        return attempts.values().stream().filter(a -> a.requestId().equals(requestId))
            .findFirst();
    }

    @Override
    public synchronized void save(LoginAttempt attempt){
        attempts.put(attempt.playerId(), attempt);
    }

    @Override
    public synchronized void deleteByUser(long userId){
        latest.values().removeIf(entry -> entry.userId() == userId);
        attempts.values().removeIf(a -> a.userId() == userId);
    }
}
