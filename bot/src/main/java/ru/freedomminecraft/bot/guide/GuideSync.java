package ru.freedomminecraft.bot.guide;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.UUID;

import ru.freedomminecraft.bot.guide.command.GuideDataSource;
import ru.freedomminecraft.bot.guide.command.GuideDataSource.Clan;
import ru.freedomminecraft.bot.guide.command.GuideDataSource.Race;
import ru.freedomminecraft.bot.guide.command.GuideDataSource.Snapshot;
import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest;
import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest;

public final class GuideSync {
    private final GuideRepository repository;

    public GuideSync(GuideRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    private static void require(boolean valid) {
        if (!valid) {
            throw new IllegalArgumentException("Некорректный снимок путеводителя");
        }
    }

    private static UUID uuid(String text) {
        require(text != null);
        UUID id = UUID.fromString(text);
        require(id.toString().equalsIgnoreCase(text));
        return id;
    }

    public void save(RaceSnapshotRequest request) {
        var names = new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
        require(request.revision() > 0);
        for (var race : request.races()) {
            require(race.name() != null && !race.name().isBlank()
                && names.add(race.name().strip()) && race.playerCount() >= 0);
        }
        repository.saveRaces(request);
    }

    public void save(ClanSnapshotRequest request) {
        var ids = new HashSet<UUID>();
        require(request.revision() > 0);
        for (var clan : request.clans()) {
            require(ids.add(uuid(clan.clanUuid())));
            uuid(clan.leaderUuid());
            require(clan.tag() != null && !clan.tag().isBlank()
                && clan.leaderNick() != null && !clan.leaderNick().isBlank()
                && clan.deputyNicks().stream().noneMatch(String::isBlank)
                && clan.memberCount() > clan.deputyNicks().size());
        }
        repository.saveClans(request);
    }

    public GuideDataSource races() {
        return () -> repository.findRaces().map(request -> {
            var races = request.races().stream()
                .map(r -> new Race(r.name(), r.playerCount()))
                .toList();
            return new Snapshot(races, List.of());
        });
    }

    public GuideDataSource clans() {
        return () -> repository.findClans().map(request -> {
            var descriptions = repository.findDescriptions();
            var clans = request.clans().stream()
                .map(c -> {
                    UUID id = UUID.fromString(c.clanUuid());
                    return new Clan(id, UUID.fromString(c.leaderUuid()), c.tag(), c.leaderNick(), c.deputyNicks(),
                        c.memberCount(), descriptions.getOrDefault(id, ""));
                }).toList();
            return new Snapshot(List.of(), clans);
        });
    }
}
