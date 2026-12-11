package ru.freedomminecraft.plugin.guide;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import ru.freedomminecraft.common.api.guide.RaceSnapshotRequest.RaceCount;

class OriginsRaceCollectorTest {

    @Test
    void countsBothStorageFormatsAndKeepsRacesWithZeroPlayers() throws Exception {
        var assignments = new YamlConfiguration();
        assignments.loadFromString("""
            11111111-2222-3333-4444-555555555555:
              origin: ' ЧЕЛОВЕК '
            11111111-2222-3333-4444-555555555556: человек
            11111111-2222-3333-4444-555555555557:
              origin: removed_race
            """);

        Map<String, String> catalog = new LinkedHashMap<>();
        catalog.put("Человек", "Человек");
        catalog.put("avian", "Авиан");

        assertEquals(
            List.of(new RaceCount("Человек", 2), new RaceCount("Авиан", 0)),
            OriginsRaceCollector.toRaceCounts(catalog, assignments)
        );
    }

    @Test
    void ignoresEntriesOutsideThePrimaryLayerAndInvalidPlayerKeys() throws Exception {
        var assignments = new YamlConfiguration();
        assignments.loadFromString("""
            metadata:
              origin: человек
            '1-1-1-1-1':
              origin: человек
            11111111-2222-3333-4444-555555555555:
              other_layer: человек
            11111111-2222-3333-4444-555555555556:
              origin: ''
            """);

        assertEquals(
            List.of(new RaceCount("Человек", 0)),
            OriginsRaceCollector.toRaceCounts(Map.of("человек", "Человек"), assignments)
        );
    }
}
