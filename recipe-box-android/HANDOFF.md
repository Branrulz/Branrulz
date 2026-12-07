# Handoff notes (Dec 7, 2026)

Read this first if you're a new Claude session picking up Recipe Box.

## The app
- Recipe Box, a native Android app by North Star Software. Package `com.northstarsoftware.recipebox`, code namespace `com.branrulz.recipebox`.
- Kotlin and Jetpack Compose. AGP 8.13.2, Kotlin 2.3.0, compileSdk and targetSdk 36, minSdk 26. Paparazzi screenshot tests (`recordPaparazziDebug`, `verifyPaparazziDebug`), currently 101 tests, all passing.
- Work branch: `claude/trusting-edison-yqinwf`.
- The fridge (Family Hub) web app is out of scope unless the owner asks.

## Releases
- On Play: 1.0 (code 1) was uploaded first. 1.1 (code 2) is published on the closed testing (alpha) track.
- Ready, not uploaded yet: **1.2 (code 5)** at `play-store/RecipeBox-1.2-release.aab`. The owner uploads it to Play themselves.
- Release notes for each version are in `play-store/listing.md`. The in-app "What's new" list is in `data/WhatsNew.kt`.
- Play warnings you can ignore: missing debug symbols for `libandroidx.graphics.path.so`, and the edge-to-edge "deprecated APIs" warning, which comes from androidx activity's EdgeToEdge.

## Signing
- `keystore.properties` (gitignored) goes in this folder and points to the upload key, `northstar-recipebox-upload.jks`. On the owner's PC the key is in `C:\RecipeBox-key\`. Never commit either file.
- Upload certificate SHA-256: `04:6C:AE:FE:...:13:C9:82` (CN=North Star Software).
- Debug builds use the suffix `.test` and are named "Recipe Box test", so they install next to the real app.
- An app installed from Play is re-signed by Google, so a sideloaded APK signed with the upload key **cannot update over it**. To test over a Play install, use the internal testing track, or Play Console → App bundle explorer → download the "Signed, universal APK".
- **Grandma's recipes must be kept.** Never tell the owner to uninstall the app without exporting a backup first.

## Tap-to-trade (changed in 1.2)
- There's no Receive button and no receive card. The app listens automatically (NFC reader mode) while it's open on screen. It stops in the background, after 2 minutes with no touch (`LISTEN_FOR_MS`), while sending, and during the highlights tour. It starts again on resume, when focus comes back, or on a touch. There's no listening indicator.
- The sender uses HCE (`RecipeCardService`, AID `F0524543495045`). If nothing happens for 10 seconds, the send sheet shows a hint: "ask them to tap their screen once".
- While the app is listening on screen, tap-to-pay won't work. That's expected.
- Key files: `nfc/NfcTrade.kt`, `nfc/TradeProtocol.kt`, `MainActivity.kt`, `ui/TradeSheets.kt`.

## Other recent features
- Welcome tour (`ui/Welcome.kt`): a name and a style are required before the app can be used.
- Highlights walkthrough (`ui/Highlights.kt`): trade first, then PDF, then picture, then the rest.

## 30-second commercial (in progress)
- The script and shot list are in `play-store/promo-video.md`. Grandma and granddaughter, both blonde with blue eyes, AI-generated, open-source tools.
- Tools: ComfyUI Desktop (AMD build) on the owner's PC (RX 9070 XT 16GB, Ryzen 9 5950X, 64GB RAM, Windows 11).
  - Stills: the Z-Image-Turbo template.
  - Video: Wan 2.2 14B image-to-video, GGUF version. Avoid the 5B model; it corrupts output on this card.
- ComfyUI crashed with 0xC0000005 inside `libhipblaslt.dll` during matmul. Suggested fix: `setx TORCH_BLAS_PREFER_HIPBLASLT 0`, then fully quit and restart ComfyUI. Not yet confirmed working. Next options: update the AMD driver, or add the startup argument `--disable-smart-memory`.
- Still to do: render the stills and clips, make the real app-screen clips (scan flow, and the "Got it! From Grandma Jo" card) and the end card, add voice (Kokoro) and music (ACE-Step), edit in Kdenlive or Shotcut.
