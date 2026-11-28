# SHAHMAT / شهمات v2.0.0 — Autonomous Offline Native Android Chess Suite

**Package ID:** `com.shahmat.chess` (`versionName = "2.0.0-offline"`, `versionCode = 2`)  
**Platform:** 100% Native Android (`Kotlin 2.0.21` + `Jetpack Compose Material 3` + `Room SQLite v2` + `DataStore` + `Android NDK r27 C++17/JNI`)  
**Network Requirement:** **Strictly 0% (`android.permission.INTERNET` & `android.permission.ACCESS_NETWORK_STATE` explicitly stripped via `tools:node="remove"`)**  
**Languages:** Full Arabic (`RTL`) & English (`LTR`) UI, Coaching, Puzzles, Openings, Tournaments & Offline Android Voice TTS

---

## 1. What's New in SHAHMAT v2.0.0 (`feat/premium-v2-overhaul`)

1. **Royal Obsidian & Gilded Onyx Editorial Design System (`ui-components`)**
   - Luxury Dark Editorial & Warm Alabaster Light palettes with `ShahmatTheme`, custom adaptive vector launcher icons (`@mipmap/ic_launcher` & `@mipmap/ic_launcher_round`), direction-aware RTL/LTR layouts, and elevated board coordinate/badge anchors (`BoardBadgeAnchorCalculator`).
   - Enhanced `InteractiveChessboard` with smooth piece animation, legal move dots/capture rings, premove queueing, King-in-check radial alert, MultiPV arrows, Coach square highlights, and on-square move classification badges (`!!`, `!`, `?!`, `?`, `??`).

2. **Immutable Match Reducer, Offline Tournaments & Standalone Chess Clock (`app`)**
   - Pure, unit-tested `MatchHistoryReducer` supporting full variation/history navigation, undo/redo, live move classification, FEN/PGN import & export, and crash-safe Room checkpoint recovery.
   - **Offline Tournament Engine (`OfflineTournamentEngine`)**: Swiss, Round-Robin, and Knockout brackets for Human + Calibrated Bot rosters with Tie-Break (`Sonneborn-Berger` / `Buchholz`) standings persisted in Room v2.
   - **Standalone Physical OTB Chess Clock (`StandaloneClockScreen`)**: Full-screen dual-orientation touch clock with Fischer increment, Bronstein delay, move counters, low-time haptics, and sound alerts.

3. **Architectural Honesty & Grounded Hybrid AI Coach (`local-ai`, `chess-coach`)**
   - **19-Concept Tactical & Positional Analyzer (`ChessKnowledgeSystem`)**: Detects forks, pins, skewers, discovered attacks, hanging pieces, back-rank weaknesses, king safety, pawn structure, outposts, space, endgame opposition, and time-trouble patterns with concrete square coordinates.
   - **Honest Local Scoring & Optional GGUF Runtime**: The embedded INT8 concept scorer is transparently named and documented as `runHeuristicConceptScorer` (`HeuristicCoachFocus`), complemented by optional user-imported GGUF models via `llama.cpp` JNI (`libshahmat_llm.so`), guarded by `HallucinationGuard` so no illegal moves or inverted Stockfish evaluations ever surface.
   - **Transparent Rating Labels**: All Strength/Elo displays clearly distinguish *Self-Play Calibrated Bot Elo*, *Single-Game Estimated Performance*, and *Local Skill Estimates* from official FIDE/online ratings.

4. **Stockfish 17 NNUE + Local Syzygy Endgame Tablebase Support (`chess-engine`)**
   - 16 KB page-aligned native `libshahmat_engine.so` (`arm64-v8a` & `x86_64`) bundling `nn-37f18f62d772.nnue`, MultiPV streaming with instant coroutine cancellation, Chess960 (`UCI_Chess960`), WDL (`UCI_ShowWDL`), optional user-imported Big NNUE (`EvalFile`), and local `.rtbw`/`.rtbz` Syzygy tablebases (`SyzygyPath`).

5. **Room Database v2 & Security Hardening (`database`, `app`)**
   - Lossless `MIGRATION_1_2` upgrading v1 user databases to v2 (9 entities including `SavedTournamentEntity`, `CustomOpeningRepertoireEntity`, `CustomPuzzleCollectionEntity`, `StudyNoteEntity`, and `PlayerRatingHistoryEntity`) with exported schema `2.json` and Robolectric SQLite migration tests.
   - Zero committed keystores or hardcoded credentials: release signing reads exclusively from environment variables (`SHAHMAT_KEYSTORE_PATH`, `SHAHMAT_KEYSTORE_PASSWORD`, `SHAHMAT_KEY_ALIAS`, `SHAHMAT_KEY_PASSWORD`) or untracked `signing.properties`.

---

## 2. 14-Module Clean Architecture

```text
ShahmatChess/
├── chess-core/           # Pure Kotlin FIDE + Chess960 legal move generator, SAN, FEN, PGN, 3-fold, 50-move, insufficient material
├── chess-engine/         # Native C++17 Stockfish 17 + NNUE + Syzygy TB (libshahmat_engine.so), UCI parser, WDL, MultiPV & 100–3200 Elo bots
├── move-classification/  # 11-category live & deep review move classifier (Brilliant !! .. Blunder ??) + accuracy curves
├── local-ai/             # Native llama.cpp JNI (libshahmat_llm.so), INT8 heuristic concept scorer, HallucinationGuard & ResourceArbiter
├── chess-coach/          # 19-concept analyzer, square-specific bilingual coaching, 4 explanation levels & offline Android Voice TTS
├── opening-explorer/     # 3,865 verified ECO openings + famous opening traps with bilingual plans & continuations
├── puzzle-system/        # 1,500 verified CC0 puzzles across 15 tactical categories, 5 sub-modes, progressive hints & Mistake Memory
├── analysis-system/      # Uniform-depth Full Game Review engine, phase accuracies, move-time pacing & Critical Moment extractor
├── training-system/      # Theoretical Endgame Drills, candidate-move Analysis Practice & adaptive 6-stage Training Curriculum
├── database/             # Room SQLite v2 (MIGRATION_1_2, 9 entities, crash-recovery checkpoint) + Preferences DataStore
├── themes/               # 15 board themes (incl. custom RGB sliders & offline XP unlocks) + 10 vector/artistic piece styles
├── sound-system/         # Zero-latency SoundPool with synthesized PCM WAV effects + VibrationEffect haptics
├── ui-components/        # Royal Obsidian & Alabaster Compose theme, RTL/LTR InteractiveChessboard, badge anchors, eval bar & graph
└── app/                  # MatchHistoryReducer, OfflineTournamentEngine, Standalone OTB Clock, 17 Compose screens & PGN FileProvider
```

---

## 3. Verifying Zero Network Permissions & Native Binaries

```bash
# 1. Confirm ZERO network permissions exist in the merged APK manifest:
$ANDROID_HOME/build-tools/35.0.0/aapt2 dump permissions app/build/outputs/apk/debug/app-debug.apk
# Expected output:
# package: com.shahmat.chess.debug
# uses-permission: name='android.permission.VIBRATE'
# permission: com.shahmat.chess.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION
# uses-permission: name='com.shahmat.chess.debug.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'

# 2. Verify bundled native engines & offline datasets:
unzip -l app/build/outputs/apk/debug/app-debug.apk | grep -E "lib/.*\.so|assets/.*"
```

---

## 4. Reproducible Build, Test & Release Signing Commands

```bash
export JAVA_HOME=/opt/jdk-17
export ANDROID_HOME=/opt/android-sdk

# Run unit & dataset verification tests across all modules:
./gradlew :chess-core:test testDebugUnitTest --no-daemon

# Build Debug APK:
./gradlew :app:assembleDebug --no-daemon

# Build Signed Release APK (supply your own local keystore via env vars — never commit keystores):
SHAHMAT_KEYSTORE_PATH=/secure/path/release.jks \
SHAHMAT_KEYSTORE_PASSWORD="..." \
SHAHMAT_KEY_ALIAS="shahmat" \
SHAHMAT_KEY_PASSWORD="..." \
./gradlew :app:assembleRelease --no-daemon
```
