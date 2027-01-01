# How to Use — ChessReview Android

[Türkçe Rehber](HOW_TO_USE.tr.md) | [Back to README](README.md)

## 1. Installing the APK

1. Download `ChessReview-Android.apk` from the [latest release](https://github.com/ldmraerher/chess-review-android/releases/latest).
2. Open the downloaded file on your Android device (`arm64-v8a`, Android 8.0 or newer).
3. If prompted, allow "Install unknown apps" for your browser or file manager.

## 2. Reviewing Your Chess.com Games

1. Open **ChessReview** and enter your Chess.com username in the **Games** or **Settings** tab.
2. Tap **Fetch** or **Review Latest Game**.
3. Tap any match to start the on-device Stockfish 19 analysis.

> **Note on Chess.com Public API timing:** Chess.com's public read-only archive usually takes a couple of minutes to publish a freshly finished live game. For zero-wait analysis right after a game ends, use the **Share** option below.

## 3. Instant Zero-Wait Review (Share Sheet / Clipboard)

- **Via Android Share Menu (Recommended):** When a game ends in the Chess.com Android app, tap **Share Game** and pick **Analyze with ChessReview** (supports both Chess.com game URLs and PGN shares — resolves live games with zero delay).
- **Via Clipboard:** Copy a Chess.com game link or PGN and switch to **ChessReview** — a top banner lets you launch analysis in one tap.
- **Background Notifications:** Enable **Background Match Alerts** in Settings and grant notification permission. `WorkManager` checks periodically (Android system minimum 15-minute interval) and sends a notification when a new finished game appears.

## 4. Using the Review Board

- **Next Key Moment & Smooth Playback:** Tap the green bottom button to walk move by move smoothly toward the next critical turning point (`!!`, `!`, `?!`, `?`, `??`). Customize stepping speed in **Settings -> Move Playback Speed** (`Slow`, `Normal`, `Fast`, `Instant`).
- **Coach Explanations:** Explains why strong moves work, why mistakes create weaknesses, how your opponent could exploit them, and why Stockfish recommended an alternative.
- **Retry & Show Follow-Up:** Replay mistakes with hints to find the best move yourself, or play Stockfish's best continuation live on the board.
- **Explore & Summary:** Play custom lines directly on the board to get live Stockfish 19 evals, or tap **Summary** to inspect overall White/Black Accuracy % and move counts.
