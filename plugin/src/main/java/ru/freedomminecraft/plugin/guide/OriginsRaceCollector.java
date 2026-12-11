package ru.freedomminecraft.plugin.guide;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.LinkedHashMap;

import com.starshootercity.AddonLoader;
import com.starshootercity.OriginSwapper;
import org.bukkit.configuration.ConfigurationSection;

import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest.RaceCount;

public final class OriginsRaceCollector {
    private static final String LAYER = "origin";

    public List<RaceCount> collect() {
        var origins = AddonLoader.getOrigins(LAYER);
        var assignments = OriginSwapper.getOriginFileConfiguration();
        if (origins.isEmpty() || assignments == null) {
            throw new IllegalStateException("Данные Origins-Reborn еще не загружены");
        }

        Map<String, String> catalog = new LinkedHashMap<>();
        for (var origin : origins) {
            catalog.put(origin.getName(), origin.getNameForDisplay());
        }
        return toRaceCounts(catalog, assignments);
    }

    static List<RaceCount> toRaceCounts(
        Map<String, String> catalog, ConfigurationSection assignments
    ) {
        Map<String, Integer> counts = countAssignments(assignments);
        return catalog.entrySet().stream()
            .map(race -> new RaceCount(
                race.getValue(),
                counts.getOrDefault(originKey(race.getKey()), 0)
            ))
            .toList();
    }

    private static String originKey(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    static Map<String, Integer> countAssignments(ConfigurationSection assignments) {
        Map<String, Integer> counts = new HashMap<>();

        for (String playerKey : assignments.getKeys(false)) {
            if (!isPlayerUuid(playerKey)) {
                continue;
            }

            String name = switch (assignments.get(playerKey)) {
                case ConfigurationSection player -> player.getString(LAYER);
                case String legacy -> legacy;
                case null, default -> null;
            };

            if (name != null && !name.isBlank()) {
                counts.merge(originKey(name), 1, Integer::sum);
            }
        }

        return counts;
    }

    private static boolean isPlayerUuid(String key) {
        try {
            return UUID.fromString(key).toString().equalsIgnoreCase(key);
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }
}
