package ru.freedomminecraft.bot.guide;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest;

public interface GuideRepository {
    void saveRaces(RaceSnapshotRequest request);

    void saveClans(ClanSnapshotRequest request);

    Optional<RaceSnapshotRequest> findRaces();

    Optional<ClanSnapshotRequest> findClans();

    Map<UUID, String> findDescriptions();

    void saveDescription(UUID clanId, String text);
}
