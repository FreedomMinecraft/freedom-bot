package ru.freedomminecraft.bot.privacy;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class InMemoryConsentRepository implements ConsentRepository {
    private final Map<Long, Instant> consents = new HashMap<>();

    @Override
    public synchronized boolean hasConsent(long userId){
        return consents.containsKey(userId);
    }

    @Override
    public synchronized void give(long userId, Instant givenAt){
        consents.putIfAbsent(userId, givenAt);
    }

    @Override
    public synchronized boolean revoke(long userId){
        return consents.remove(userId) != null;
    }
}
