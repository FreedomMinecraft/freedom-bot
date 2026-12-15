package ru.freedomminecraft.bot.guide;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest;

public class InMemoryGuideRepository implements GuideRepository{
    private final Map<UUID, String> descriptions = new HashMap<>();
    private RaceSnapshotRequest races;
    private ClanSnapshotRequest clans;

    @Override
    public synchronized void saveRaces(RaceSnapshotRequest request){
        if (races == null || request.revision() > races.revision()){
            races = request;
        }
    }

    @Override
    public synchronized void saveClans(ClanSnapshotRequest request){
        if (clans == null || request.revision() > clans.revision()){
            clans = request;
        }
    }

    @Override
    public synchronized Optional<RaceSnapshotRequest> findRaces(){
        return Optional.ofNullable(races);
    }

    @Override
    public synchronized Optional<ClanSnapshotRequest> findClans(){
        return Optional.ofNullable(clans);
    }

    @Override
    public synchronized Map<UUID, String> findDescriptions(){
        return Map.copyOf(descriptions);
    }

    @Override
    public synchronized void saveDescription(UUID clanId, String text){
        descriptions.put(clanId, text);
    }
}
