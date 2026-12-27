# ChessReview Android

[Türkçe](README.tr.md) | [How to Use](HOW_TO_USE.md) | [Changelog](CHANGELOG.md) | [iOS Version](https://github.com/ldmraerher/chess-review-ios)

An **unofficial, completely free, open-source** Android post-game chess analyzer powered by a locally bundled **Stockfish 19 (NNUE)** engine (`arm64-v8a` JNI). Review unlimited games directly on your phone without subscriptions, ads, or external servers.

> **Disclaimer:** This is an independent open-source project. It is **not affiliated with, endorsed by, or officially connected to Chess.com** in any way. It only reads publicly available game archives via Chess.com's read-only PubAPI or PGNs you import yourself.

---

## Features

- **Unlimited Local Reviews:** Stockfish 19 (`sf_19` + NNUE) compiled natively for Android `arm64-v8a`. No cloud server or PC required.
- **Move Classifications & Accuracy:**
  - `!!` Brilliant, `!` Great, `★` Best, `✓` Excellent, `•` Good, `📖` Book, `?!` Inaccuracy, `?` Mistake, `??` Blunder
  - Separate White and Black accuracy percentages and move breakdown
- **Step-by-Step Analysis Board:**
  - Best move arrows and destination square badges
  - Live **Evaluation Bar** and touch-scrubbable **Advantage Graph**
  - **Show Follow-Up:** Step through Stockfish 19's recommended continuation move by move
  - **Explore Mode:** Move any piece on the board to test "what-if" lines with live MultiPV evaluation
- **Zero-Server Match Import:**
  - Fetch recent games from your Chess.com username
  - Direct **Share Sheet receiver** (`Share -> ChessReview` inside Chess.com)
  - Automatic clipboard PGN detection and `.pgn` file opening
  - Periodic background match check via `WorkManager` with local notifications
- **Bilingual UI:** Full **English** and **Turkish** support (follows system language or manual switch in Settings).

## Installation

Download `ChessReview-Android.apk` from [Releases](https://github.com/ldmraerher/chess-review-android/releases) and open it on your Android device (Android 8.0+ / `arm64-v8a`).

See [HOW_TO_USE.md](HOW_TO_USE.md) for setup and usage instructions.

## License

Licensed under the **GNU General Public License v3.0 (GPL v3)** because it links with [Stockfish](https://stockfishchess.org). Always free and open source.
