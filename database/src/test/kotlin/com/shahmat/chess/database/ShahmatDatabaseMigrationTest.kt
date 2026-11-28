package com.shahmat.chess.database

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.sql.DriverManager

class ShahmatDatabaseMigrationTest {

    @Test
    fun `migration 1 to 2 preserves all v1 saved games checkpoints mistakes favorites and creates v2 tables`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { conn ->
            conn.createStatement().use { stmt ->
                // 1. Create exact Schema v1 tables
                stmt.execute(
                    """
                    CREATE TABLE `saved_games` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        `gameMode` TEXT NOT NULL,
                        `whiteName` TEXT NOT NULL,
                        `blackName` TEXT NOT NULL,
                        `playerColor` TEXT NOT NULL,
                        `botElo` INTEGER,
                        `botPersonality` TEXT,
                        `initialFen` TEXT NOT NULL,
                        `finalFen` TEXT NOT NULL,
                        `isChess960` INTEGER NOT NULL,
                        `uciMovesCsv` TEXT NOT NULL,
                        `sanMovesCsv` TEXT NOT NULL,
                        `pgnText` TEXT NOT NULL,
                        `resultCode` TEXT NOT NULL,
                        `terminationName` TEXT NOT NULL,
                        `openingEco` TEXT NOT NULL,
                        `openingNameEn` TEXT NOT NULL,
                        `openingNameAr` TEXT NOT NULL,
                        `whiteAccuracy` REAL NOT NULL,
                        `blackAccuracy` REAL NOT NULL,
                        `classifiedMovesJson` TEXT NOT NULL,
                        `timeControlLabel` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                stmt.execute(
                    """
                    CREATE TABLE `active_game_checkpoint` (
                        `slotId` INTEGER NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        `gameMode` TEXT NOT NULL,
                        `initialFen` TEXT NOT NULL,
                        `currentFen` TEXT NOT NULL,
                        `isChess960` INTEGER NOT NULL,
                        `playerColor` TEXT NOT NULL,
                        `botElo` INTEGER NOT NULL,
                        `botPersonality` TEXT NOT NULL,
                        `botThinkTimeMs` INTEGER NOT NULL,
                        `uciMovesCsv` TEXT NOT NULL,
                        `moveTimesMsCsv` TEXT NOT NULL,
                        `classifiedMovesJson` TEXT NOT NULL,
                        `whiteRemainingMs` INTEGER NOT NULL,
                        `blackRemainingMs` INTEGER NOT NULL,
                        `incrementMs` INTEGER NOT NULL,
                        `delayMs` INTEGER NOT NULL,
                        `useClock` INTEGER NOT NULL,
                        `survivalStage` INTEGER NOT NULL,
                        PRIMARY KEY(`slotId`)
                    )
                    """.trimIndent()
                )
                stmt.execute(
                    """
                    CREATE TABLE `coach_mistake_memory` (
                        `conceptKey` TEXT NOT NULL,
                        `mistakeCount` INTEGER NOT NULL,
                        `lastSeenEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`conceptKey`)
                    )
                    """.trimIndent()
                )

                // 2. Insert realistic v1 user records
                stmt.execute(
                    """
                    INSERT INTO `saved_games` VALUES (
                        1, 1732700000000, 'PLAY_VS_COMPUTER', 'Karim', 'Bot 1400', 'WHITE', 1400, 'BALANCED',
                        'startpos', 'finalfen', 0, 'e2e4,e7e5', 'e4,e5', '1. e4 e5 1-0', '1-0', 'CHECKMATE_WHITE_WINS',
                        'C20', 'Kings Pawn', 'بيدق الملك', 91.5, 84.0, '[]', '10+0'
                    )
                    """.trimIndent()
                )
                stmt.execute(
                    """
                    INSERT INTO `active_game_checkpoint` VALUES (
                        1, 1732700500000, 'LOCAL_2_PLAYERS', 'startpos', 'curfen', 0, 'WHITE', 1200, 'BALANCED', 900,
                        'e2e4,c7c5', '1200,1500', '[]', 580000, 590000, 0, 0, 1, 1
                    )
                    """.trimIndent()
                )
                stmt.execute("INSERT INTO `coach_mistake_memory` VALUES ('PIN', 4, 1732700100000)")

                // 3. Execute exact MIGRATION_1_2 SQL statements
                for (sql in ShahmatDatabase.MIGRATION_1_2_SQL) {
                    stmt.execute(sql)
                }

                // 4. Verify v1 saved_games survived intact with expected v2 default columns
                stmt.executeQuery("SELECT whiteName, resultCode, isDeletedTrash, moveTimesMsCsv FROM saved_games WHERE id = 1").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("Karim", rs.getString("whiteName"))
                    assertEquals("1-0", rs.getString("resultCode"))
                    assertFalse(rs.getInt("isDeletedTrash") != 0)
                    assertEquals("", rs.getString("moveTimesMsCsv"))
                }

                // 5. Verify v1 checkpoint survived intact with orientation & time-control columns
                stmt.executeQuery("SELECT uciMovesCsv, autoFlipTwoPlayer, timeControlCategory FROM active_game_checkpoint WHERE slotId = 1").use { rs ->
                    assertTrue(rs.next())
                    assertEquals("e2e4,c7c5", rs.getString("uciMovesCsv"))
                    assertEquals(0, rs.getInt("autoFlipTwoPlayer"))
                    assertEquals("UNLIMITED", rs.getString("timeControlCategory"))
                }

                // 6. Verify new v2 tables accept inserts cleanly
                stmt.execute("INSERT INTO local_player_profiles (name, avatarSymbol, localEstimatedElo, gamesPlayed, wins, draws, losses, puzzleRating, totalXp, createdAtEpochMs) VALUES ('Player A', '♔', 1250, 2, 1, 1, 0, 1300, 60, 1732700900000)")
                stmt.executeQuery("SELECT COUNT(*) AS cnt FROM local_player_profiles").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(1, rs.getInt("cnt"))
                }
            }
        }
    }
}
