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

- **Via Android Share Menu (Recommended):** When a game ends in the Chess.com Android app, tap **Share -> Share PGN** (or Share text) and choose **ChessReview**. The review screen opens immediately.
- **Via Clipboard:** Copy the PGN in Chess.com and switch to **ChessReview** — a top banner lets you launch analysis in one tap.
- **Background Notifications:** Enable **Background Match Alerts** in Settings and grant notification permission. `WorkManager` checks periodically (Android system minimum 15-minute interval) and sends a notification when a new finished game appears.

## 4. Using the Review Board

- **Controls:** Flip board, Jump to start, Previous move, Auto-play, Next move, Jump to end.
- **Show Follow-Up:** Step through Stockfish 19's recommended best continuation directly on the board.
- **Explore What-If Moves:** Tap any piece and move it to a legal square to evaluate custom lines live. Tap **Back to Game** to return.
- **Summary Tab:** Check overall White/Black Accuracy % and counts for `!!`, `!`, `★`, `?!`, `?`, `??`.
