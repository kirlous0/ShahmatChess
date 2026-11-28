# SHAHMAT v2.0.0 Overhaul — Architecture, Security & Verification Summary

## 1. Security & Offline-Only Guarantees
- **Manifest Hardening**: `app/src/main/AndroidManifest.xml` explicitly removes `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` with `tools:node="remove"`, preventing any transitive library from introducing network access.
- **Zero Repository Secrets**: Removed `keystore/` from the working tree, enforced `.gitignore` blocks on `*.jks`, `*.keystore`, and `signing.properties`, and added a CI gate in `.github/workflows/android-build.yml` that fails if any keystore file or network permission appears.
- **Environment-Driven Release Signing**: `app/build.gradle.kts` configures release signing strictly when `SHAHMAT_KEYSTORE_PATH` (or untracked local `signing.properties`) is provided at build time.

## 2. Database Schema v2 (`MIGRATION_1_2`)
- Upgraded `ShahmatDatabase` from version `1` to `2` with lossless `MIGRATION_1_2` (`CREATE TABLE IF NOT EXISTS` + `ALTER TABLE saved_games ADD COLUMN moveTimesJson TEXT NOT NULL DEFAULT '[]'`).
- Added 5 new offline entities:
  1. `SavedTournamentEntity` (Swiss, Round-Robin, Knockout tournaments)
  2. `CustomOpeningRepertoireEntity` (personal opening lines)
  3. `CustomPuzzleCollectionEntity` (offline custom/imported puzzle packs)
  4. `StudyNoteEntity` (board annotations & study notebooks)
  5. `PlayerRatingHistoryEntity` (local skill & puzzle progression history)
- Verified with `ShahmatDatabaseMigrationTest` (Robolectric + SQLite) and exported Room schema `database/schemas/com.shahmat.chess.database.ShahmatDatabase/2.json`.

## 3. Native Engines & Architectural Honesty
- **Stockfish 17 JNI (`libshahmat_engine.so`)**: Built from C++17 source for `arm64-v8a` (NEON) and `x86_64` (SSE4.1/POPCNT) with 16 KB page alignment (`-Wl,-z,max-page-size=16384`), bundled `nn-37f18f62d772.nnue` (`EvalFileSmall`), optional Big NNUE (`EvalFile`), and local Syzygy `.rtbw`/`.rtbz` tablebase support (`SyzygyPath`).
- **Local AI Runtime (`libshahmat_llm.so`)**: Combines an honest INT8 heuristic concept scorer (`runHeuristicConceptScorer`) with optional local GGUF inference (`llama.cpp`), protected by `HallucinationGuard` legal-move and Stockfish-eval sign verification.
- **Offline Datasets**:
  - `verified_puzzles.json`: 1,500 unique, legally verified tactical puzzles across 15 categories (`399..3001` rating range).
  - `eco_openings.json`: 3,865 unique verified ECO opening lines (`A00..E99`) + curated opening traps.
