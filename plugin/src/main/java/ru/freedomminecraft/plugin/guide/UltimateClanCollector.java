package ru.freedomminecraft.plugin.guide;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import me.ulrich.clans.Clans;
import me.ulrich.clans.api.PlayerAPIManager;
import me.ulrich.clans.data.ClanData;
import me.ulrich.clans.data.PlayerData;

import ru.freedomminecraft.common.api.guide.ClanSnapshotRequest.ClanInfo;

public final class UltimateClanCollector {
    public List<ClanInfo> collect(Clans ultimateClans) {
        PlayerAPIManager players = ultimateClans.getPlayerAPI();

        return ultimateClans.getClanAPI().getAllClansData().stream()
            .map(clan -> toClanInfo(clan, players))
            .sorted(Comparator.comparing(ClanInfo::tag, String.CASE_INSENSITIVE_ORDER))
            .toList();
    }

    static ClanInfo toClanInfo(ClanData clan, PlayerAPIManager players) {
        UUID leader = clan.getLeader();

        Set<UUID> deputies = new LinkedHashSet<>(clan.getMods());
        deputies.remove(leader);

        Set<UUID> members = new HashSet<>(clan.getMembers());
        members.add(leader);
        members.addAll(deputies);

        List<String> deputyNicks = deputies.stream()
            .map(uuid -> playerName(players, uuid))
            .toList();

        return new ClanInfo(
            clan.getId().toString(),
            clan.getTagNoColor(),
            leader.toString(),
            playerName(players, leader),
            deputyNicks,
            members.size()
        );
    }

    private static String playerName(PlayerAPIManager players, UUID uuid) {
        return players.getPlayerData(uuid)
            .map(PlayerData::getName)
            .filter(name -> !name.isBlank())
            .orElseThrow(() -> new IllegalStateException(
                "UltimateClans не вернул игровой ник для " + uuid));
    }
}
