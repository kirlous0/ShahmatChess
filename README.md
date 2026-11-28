# SHAHMAT / شهمات — Autonomous Offline Native Android Chess Suite

**Package ID:** `com.shahmat.chess`  
**Platform:** 100% Native Android (`Kotlin 2.0.21` + `Jetpack Compose Material 3` + `Room SQLite` + `DataStore` + `Android NDK r27 C++20/JNI`)  
**Network Requirement:** **Strictly 0% (`android.permission.INTERNET` explicitly stripped from manifest)**  
**Languages:** Full Arabic (`RTL`) & English (`LTR`) UI, Coaching, Puzzles, Openings & Offline Voice TTS

---

## 1. Built & Verified Release Deliverables

| Deliverable | Path | Size | Details |
|---|---|---|---|
| **Signed Release APK** | `releases/SHAHMAT-v1.0.0-release-signed.apk` | **31 MB** | Signed with APK Signature Scheme v2 (`RSA-2048`), includes `arm64-v8a` & `x86_64` native engines & full offline datasets |
| **Debug APK** | `releases/SHAHMAT-v1.0.0-debug.apk` | **37 MB** | Debuggable build (`com.shahmat.chess.debug`) with full symbols & inspection support |
| **Architecture & AI Design** | `docs/ARCHITECTURE_AND_AI_DESIGN.md` | — | 14-module Clean Architecture, Stockfish 17 JNI, Hybrid AI Coach & `llama.cpp` runtime |
| **Move Classification Spec** | `docs/MOVE_CLASSIFICATION_SPEC.md` | — | Mathematical formulas for all 11 move classes, Accuracy vs Performance Estimate |
| **Empirical Elo Benchmarks** | `docs/ELO_BENCHMARK_RESULTS.md` | — | 112-game Stockfish 17 NNUE calibration gauntlet & 95% confidence intervals |
| **GPLv3 & OSS Compliance** | `LICENSE` & `THIRD_PARTY_LICENSES.md` | — | Verbatim GNU GPLv3, `llama.cpp` MIT, and Lichess CC0 Public Domain attributions |

---

## 2. 14-Module Clean Architecture

```text
ShahmatChess/
├── chess-core/           # Pure Kotlin FIDE + Chess960 legal move generator, SAN, FEN, PGN, 3-fold, 50-move, insufficient material
├── chess-engine/         # Native C++20 Stockfish 17 + NNUE (libshahmat_engine.so), UCI parser, WDL, MultiPV & calibrated 100–3200 Elo bots
├── move-classification/  # Original 11-category live & deep review move classifier (Brilliant !! .. Blunder ??) + accuracy curves
├── local-ai/             # Native llama.cpp JNI (libshahmat_llm.so), embedded 24->17 pedagogical neural scorer, HallucinationGuard & ResourceArbiter
├── chess-coach/          # 17-concept Grandmaster analyzer, 4 explanation levels, 10 interactive tools & offline Android Voice Coach (TTS)
├── opening-explorer/     # 3,865 bundled ECO openings + 6 famous traps with bilingual ideas, strengths, weaknesses & continuations
├── puzzle-system/        # 1,500 verified CC0 puzzles across 15 categories, 5 sub-modes, 3-stage progressive hints & local Puzzle Generator
├── analysis-system/      # Uniform-depth Full Game Review engine, phase accuracies, distinct Performance Elo & Critical Moment extractor
├── training-system/      # 6 theoretical Endgame Drills, candidate-move Analysis Practice & adaptive 6-stage Training Journey
├── database/             # Room SQLite (saved games, atomic crash-recovery checkpoint, mistake memory, favorites, daily activity) + DataStore
├── themes/               # 15 board themes (incl. custom RGB sliders & offline XP store) + 10 vector/3D/artistic piece styles
├── sound-system/         # Zero-latency SoundPool with 12 synthesized PCM WAV effects + VibrationEffect haptics
├── ui-components/        # Luxury Dark Editorial & Light themes, RTL/LTRInteractiveChessboard, drag/tap/castling animations, eval bar & graph
└── app/                  # Navigation coordinator, precision chess clocks, all 15 screens, all 20 game modes & FileProvider PGN sharing
```

---

## 3. Verifying Zero Internet Permission & APK Signature

```bash
# 1. Confirm ZERO network permissions exist in the compiled APK manifest:
$ANDROID_HOME/build-tools/35.0.0/aapt2 dump permissions releases/SHAHMAT-v1.0.0-release-signed.apk
# Output:
# package: com.shahmat.chess
# uses-permission: name='android.permission.VIBRATE'

# 2. Verify cryptographic APK Signature Scheme v2:
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --verbose releases/SHAHMAT-v1.0.0-release-signed.apk
```

---

## 4. Reproducible Build & Test Commands

```bash
export ANDROID_HOME=/opt/android-sdk
export GRADLE_USER_HOME=/opt/gradle-home

# Run all unit tests across rules core, UCI parser, move classification, anti-hallucination guard, coach & training:
./gradlew :chess-core:test testDebugUnitTest --no-daemon

# Build Debug & Signed Release APKs from source:
./gradlew :app:assembleDebug :app:assembleRelease --no-daemon
```
