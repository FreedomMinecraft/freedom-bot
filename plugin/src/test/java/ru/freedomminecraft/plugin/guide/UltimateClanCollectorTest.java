package ru.freedomminecraft.plugin.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import me.ulrich.clans.api.PlayerAPIManager;
import me.ulrich.clans.data.ClanData;
import me.ulrich.clans.data.PlayerData;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest.ClanInfo;

class UltimateClanCollectorTest {

    private static final UUID CLAN_ID =
        UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID LEADER =
        UUID.fromString("11111111-2222-3333-4444-555555555556");
    private static final UUID DEPUTY =
        UUID.fromString("11111111-2222-3333-4444-555555555557");
    private static final UUID MEMBER =
        UUID.fromString("11111111-2222-3333-4444-555555555558");

    @Test
    void mapsTagAndLeaderForAClanOfOne() {
        var clan = clan(List.of(LEADER), List.of());

        assertEquals(
            new ClanInfo(CLAN_ID.toString(), "Фонд", LEADER.toString(), "Leader", List.of(), 1),
            UltimateClanCollector.toClanInfo(clan, players(Map.of(LEADER, "Leader")))
        );
    }

    @Test
    void countsEachUuidOnceAndKeepsOnlyDeputyNamesInTheDeputyList() {
        var clan = clan(List.of(MEMBER, MEMBER), List.of(LEADER, DEPUTY, DEPUTY));
        var result = UltimateClanCollector.toClanInfo(
            clan, players(Map.of(LEADER, "Leader", DEPUTY, "Deputy"))
        );

        assertEquals(3, result.memberCount());
        assertEquals(List.of("Deputy"), result.deputyNicks());
    }

    @Test
    void failsIfARepresentativeHasNoUsableGameName() {
        var clan = clan(List.of(LEADER, DEPUTY), List.of(DEPUTY));

        assertThrows(IllegalStateException.class, () ->
            UltimateClanCollector.toClanInfo(clan, players(Map.of()))
        );
        assertThrows(IllegalStateException.class, () ->
            UltimateClanCollector.toClanInfo(clan, players(Map.of(LEADER, "Leader", DEPUTY, " ")))
        );
    }

    private static ClanData clan(List<UUID> members, List<UUID> deputies) {
        return new ClanData(
            CLAN_ID, "§aФонд", "Игровое описание", LEADER, true, List.of(),
            0, null, members, List.of(), false, 0, "Фонд", deputies, List.of(),
            null, 0.0, 1, null, null, null, null, 0, 0, null, null, 0
        );
    }

    private static PlayerAPIManager players(Map<UUID, String> names) {
        return new PlayerAPIManager(null) {
            @Override
            public Optional<PlayerData> getPlayerData(UUID id) {
                return Optional.ofNullable(names.get(id))
                    .map(name -> new PlayerData(
                        id, name, null, 0, 0, 0, 0, 0, 0, null, "DisplayAlias",
                        null, null, null, 0, true, null
                    ));
            }
        };
    }
}
