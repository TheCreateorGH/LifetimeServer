package com.tyct.lifetimeserverplugin.orewatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.File;
import java.util.UUID;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OreWatchDatabaseTest {
    @TempDir
    File temporaryDirectory;

    @Test
    void persistsVeinsPlayerScoreAndReviewEntries() throws Exception {
        UUID playerId = UUID.randomUUID();
        File databaseFile = new File(temporaryDirectory, "ore-watch.db");
        try (OreWatchDatabase database = new OreWatchDatabase(
                databaseFile, Logger.getLogger("OreWatchDatabaseTest"))) {
            OreVeinRecord vein = new OreVeinRecord(
                    playerId,
                    "Miner",
                    1_700_000_000_000L,
                    "world",
                    12,
                    30,
                    -4,
                    OreType.DIAMOND,
                    true,
                    2,
                    "FORTUNE_2",
                    2,
                    6,
                    4,
                    false,
                    false,
                    false,
                    3,
                    1,
                    20,
                    false,
                    45.0,
                    true,
                    4.5,
                    7.25);
            database.saveVein(vein, 7.25, 1, 1_700_000_005_000L).join();

            OreWatchDatabase.PlayerState state = database.loadPlayerStates().getFirst();
            assertEquals("DIAMOND", state.lastOre());
            assertEquals(3, state.sameOreStreak());

            OreWatchDatabase.PlayerReport report = database.playerReport(playerId.toString()).join();
            assertNotNull(report);
            assertEquals(7.25, report.player().score(), 0.0001);
            assertEquals("DIAMOND", report.veins().getFirst().ore());
            assertEquals(2, report.veins().getFirst().count());

            database.addReview(playerId, "cleared", "Staff", "Reviewed evidence", 1_700_000_006_000L)
                    .join();
            report = database.playerReport("miner").join();
            assertEquals("cleared", report.reviews().getFirst().status());
        }
    }
}
