package ru.freedomminecraft.bot.twofactor;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public class InMemoryTrustedIpRepository implements TrustedIpRepository{
    private record Entry(long userId, UUID playerId, String ip){
        private Entry{
            Objects.requireNonNull(playerId);
            Objects.requireNonNull(ip);
            if (ip.isBlank()){
                throw new IllegalArgumentException("Пустой IP");
            }
        }
    }

    private final Set<Entry> entries = new HashSet<>();

    @Override
    public synchronized boolean isTrusted(long userId, UUID playerId, String ip){
        return entries.contains(new Entry(userId, playerId, ip));
    }

    @Override
    public synchronized void remember(long userId, UUID playerId, String ip){
        entries.add(new Entry(userId, playerId, ip));
    }

    @Override
    public synchronized List<String> findByUser(long userId){
        return entries.stream()
            .filter(entry -> entry.userId() == userId)
            .map(Entry::ip)
            .distinct()
            .sorted()
            .toList();
    }

    @Override
    public synchronized void deleteByUser(long userId){
        entries.removeIf(entry -> entry.userId() == userId);
    }
}
