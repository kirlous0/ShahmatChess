# Third-Party Open Source Notices & Asset Licenses

SHAHMAT (`com.shahmat.chess`) is distributed under the **GNU General Public License v3.0 or later (`GPL-3.0-or-later`)** in compliance with Stockfish's license. Below is the complete inventory of open-source components and offline datasets bundled in this project:

## 1. Stockfish 17 Chess Engine & NNUE Network
- **Upstream Repository:** https://github.com/official-stockfish/Stockfish (tag `sf_17`)
- **Bundled Network:** `nn-37f18f62d772.nnue` (Official Stockfish NNUE evaluation network)
- **Local Source Path:** `chess-engine/src/main/cpp/stockfish/` and JNI wrapper `chess-engine/src/main/cpp/shahmat_uci_session.*`
- **License:** GNU General Public License v3.0 (`LICENSE`)

## 2. llama.cpp On-Device Inference Engine
- **Upstream Repository:** https://github.com/ggml-org/llama.cpp
- **Local JNI Wrapper:** `local-ai/src/main/cpp/shahmat_llm_jni.cpp` (`libshahmat_llm.so`)
- **License:** MIT License — Copyright (c) 2023–2026 Georgi Gerganov and contributors.

## 3. Lichess Open Chess Puzzle Database (1,500 Curated Puzzles)
- **Upstream Dataset:** https://database.lichess.org/#puzzles
- **Bundled Asset:** `puzzle-system/src/main/assets/puzzles/verified_puzzles.json`
- **License:** Creative Commons CC0 1.0 Universal (Public Domain Dedication).

## 4. Lichess Chess Openings Encyclopedia (3,865 ECO Entries)
- **Upstream Dataset:** https://github.com/lichess-org/chess-openings
- **Bundled Asset:** `opening-explorer/src/main/assets/openings/eco_openings.json`
- **License:** Creative Commons CC0 1.0 Universal (Public Domain Dedication).

## 5. Synthesized Audio Effects (`sfx_*.wav`)
- **Bundled Assets:** `sound-system/src/main/res/raw/sfx_*.wav` (12 16-bit PCM acoustic waveforms)
- **Origin:** Original procedural synthesis generated via `scripts/build_offline_assets.py` (Zero third-party copyrighted audio samples).

## 6. AndroidX, Jetpack Compose, Room, DataStore & Kotlin Standard Libraries
- **License:** Apache License, Version 2.0 (https://www.apache.org/licenses/LICENSE-2.0).
