package ru.freedomminecraft.common.api.guide;

import java.util.List;

public record RaceSnapshotRequest(long revision, List<RaceCount> races) {
    public RaceSnapshotRequest {
        races = List.copyOf(races);
    }

    public record RaceCount(String name, int playerCount) {
    }
}
