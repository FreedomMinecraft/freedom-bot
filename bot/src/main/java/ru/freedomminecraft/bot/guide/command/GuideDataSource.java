package ru.freedomminecraft.bot.guide.command;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** данные для путеводителя. источник можно заменить, не меняя команды. */
@FunctionalInterface
public interface GuideDataSource {
    /** empty() означает, что снимок еще ни разу не был получен. */
    Optional<Snapshot> load();

    record Snapshot(List<Race> races, List<Clan> clans){
        public Snapshot {
            races = List.copyOf(races);
            clans = List.copyOf(clans);
        }
    }

    record Race(String name, int players){}

    record Clan(UUID id, UUID leaderId, String name, String leader, List<String> deputies,
                int members, String description){
        public Clan {
            deputies = List.copyOf(deputies);
        }
    }
}
