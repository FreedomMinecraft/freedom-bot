package ru.freedomminecraft.common.api.guide;

import java.util.List;

public record ClanSnapshotRequest(long revision, List<ClanInfo> clans) {
    public ClanSnapshotRequest {
        clans = List.copyOf(clans);
    }

    public record ClanInfo(
        String clanUuid,
        String tag,
        String leaderUuid,
        String leaderNick,
        List<String> deputyNicks,
        int memberCount
    ) {
        public ClanInfo {
            deputyNicks = List.copyOf(deputyNicks);
        }
    }
}
