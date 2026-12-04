# Recipe Box for Android 🗂️📲

The note-card recipe box as a native Android app, with **tap-to-trade**: swap recipe cards by touching two phones together, the same way tap to pay works.

## Trading a recipe
1. **Sender:** open a card and tap **📤 Send**.
2. **Receiver:** tap **📲 Receive** on the main screen.
3. Hold the **backs of the phones together**. Both phones buzz, and the receiver taps **Add to my box**.

Received cards say who they came from in small writing above the folded corner, for example *"✉ From Grandma Jo · passed along by Sam → Alex"*. Every time a card is passed on, the sender's name is added to the end, so you can always see where a recipe started. The first time you send a card, the app asks for the name to show; you can change it under **⋯ → Your name on shared cards**.

NFC must be on for both phones (Settings → Connected devices → NFC). The app offers a shortcut to that setting if it's off.

### How it works
It uses the same NFC technology as contactless payments:
- The **sender** acts like a contactless card ("host card emulation"). `RecipeCardService` answers under a private app ID, `F0524543495045`.
- The **receiver** acts like a payment terminal ("reader mode"). It asks for the recipe, reads it in 240-byte pieces, checks a CRC32 checksum, then tells the sender it's done.
- Recipes are compressed first, so a typical card takes a fraction of a second.

The exchange is in `nfc/TradeProtocol.kt`, which is plain Kotlin, so the whole tap is unit-tested on a computer by wiring the two sides together (`TradeTest.kt`).

**Phones:** Android 8.0+ with NFC. Almost all Android phones with tap to pay support sending. iPhones can't do this: Apple doesn't allow card emulation for apps like this.

## Scanning a recipe from a photo or PDF
Tap **📷 Scan recipe**, then **Take a photo** or **Choose a photo or PDF**. You can also **share** a photo, screenshot or PDF to Recipe Box from your gallery, browser or files app.

Recipe Box reads the text and sorts it into title, servings, time, ingredients, directions and notes. It then opens the result as a new card so you can fix anything before saving.

- Reading happens **on the phone**, using Google's ML Kit text recognition through Play Services, and nothing is uploaded. The reading model downloads once in the background, usually at install. After that it works offline.
- Works best on **printed** recipes: cookbooks, magazines, recipe websites, printouts and PDFs. Neat handwriting sometimes works; messy handwriting usually doesn't.
- For PDFs, the first 4 pages are read.
- The sorting logic is in `scan/RecipeParser.kt` and is tested against cookbook, website, recipe-card and all-caps layouts (`RecipeParserTest.kt`).

## Themes and lettering
Under **⚙️ Settings**:
- **🎨 Theme:** *Classic* (a wooden desk), *Christmas* (snow on a green desk, a cranberry-red top bar and tabs, gold buttons, candy-cane tape and a 🎄) or *New Year's* (gold and silver confetti on midnight blue, gold-foil tape and a 🎆). Themes are easy to add; each one is a few colors plus a desk pattern in `ui/Theme.kt`.
- **🔤 Writing:** the lettering on your cards: *Handwritten*, *Typewriter* or *Easy to read*, a very clear font designed for low vision.
- **🔍 Text size:** Normal, Large or Extra large. Everything grows together, including the ruled lines, so the writing stays on them.

## Fridge sync (paused)
Syncing with a Samsung Family Hub fridge is switched off for now while the fridge side is developed, so none of Recipe Box's own features go online. (The app still lists the internet permission, because Google's text-reading library used for scanning includes it.) The sync code is still here (`sync/`, plus its tests); to bring it back, restore the Link to fridge option and background sync in `MainActivity.kt`. See [sync-server](../sync-server/).

## Getting around
Holding the phone upright, four tabs run along the bottom:
- **🏠 Home:** your index cards, with search and **+ New card**. If a book is open, a tag shows it; tap **✕** to see all cards.
- **📚 Books:** your cookbooks as big covers. Tap one to see its cards, use **✎ Edit** to change it, or tap **+ New book**.
- **📥 Import:** scan a recipe from a photo or PDF, receive a card by tapping phones, or open a recipe file.
- **⚙️ Settings:** the theme, the lettering and text size, your name on shared cards, and backing up all your cards to a file.

Turned sideways, there are no tabs. Home shows the bookshelf above the cards, and **⋯** opens Import and Settings. Opening or editing a card always uses the full screen.

## Cookbooks
- **Your books** are on the **Books** tab (or on the shelf above the cards when the phone is sideways): **All cards**, then each cookbook, then **+ New book**. Tap a book to see just its cards.
- **Make a book** with **+ New book**: give it a name ("Grandma's Recipes", "Holiday Baking") and pick a cover color.
- **Put cards in books** from the card's **Edit** screen, under **Cookbooks**. A card can be in several books. When a book is open, **+ New card** starts the new card in that book.
- **Rename, recolor or delete** a book with **✎ Edit** (or by pressing and holding its cover). Deleting a book keeps its cards in your recipe box.
- **Search** looks through titles, ingredients, directions and notes, inside the open book if there is one. The heading shows how many cards match, and **✕** clears the search. The category buttons narrow it further.
- **Exported files** include your books. Cards received by tapping phones arrive in none of your books.

## Photos on cards
- **Add a photo** when you write or edit a card: tap **📷 Add a photo**, then take a picture or choose one from your photos. You can change or remove it any time.
- The photo shows as a small Polaroid clipped to the card on the desk, and as a bigger taped-on Polaroid on the open card. Tap it to see it full screen.
- Photos are shrunk to a sensible size (up to 1600 px) and turned the right way up. A small copy (360 px) is kept for sharing.
- **Tap-to-trade** sends the small photo with the card. It adds only a second or two of holding the phones together.
- **Fridge sync** sends the small photo.
- **Exported files** include the full-size photo, so backups keep it.

## Other features
- Lined index cards on a wooden desk, in 5 colors, with handwriting fonts
- Tap the folded corner to flip a card between ingredients and directions
- Search and category filters
- Export and import `.json` files, in the same format as the [web version](../recipe-cards/)

## Google Play
- **App ID:** `com.northstarsoftware.recipebox` (published by North Star Software). It can never change once the app is on Google Play.
- **Upload file:** `./gradlew bundleRelease` builds `app/build/outputs/bundle/release/app-release.aab`.
- **Signing:** release builds are signed with the upload key when a `keystore.properties` file sits next to this README. It's never committed, and looks like this:
  ```
  storeFile=/path/to/northstar-recipebox-upload.jks
  storePassword=…
  keyAlias=upload
  keyPassword=…
  ```
  Without it, release builds fall back to the debug key, which is fine for testing on your own phone.
- **Store listing, images and the step-by-step Play Console guide:** [`play-store/`](play-store/). **Privacy policy:** [`PRIVACY.md`](PRIVACY.md).
- **Store images** are drawn from the app's own screens by `StoreAssets.kt` into `app/build/store-assets/` whenever the unit tests run.

## Build and install
Open this folder in **Android Studio** and press **Run** with your phone plugged in (USB debugging on).

From the command line, with the Android SDK installed:
```bash
./gradlew assembleDebug
```
That builds `app/build/outputs/apk/debug/app-debug.apk`. For a small, optimized build to share with friends, run `./gradlew assembleRelease` (about 2 MB, at `app/build/outputs/apk/release/app-release.apk`). Copy the file to a phone and open it to install, allowing installs from unknown sources when asked.

> Without `keystore.properties`, the release build is signed with Android's debug key: fine for testing, not for the Play Store (see **Google Play** above).

## Tests
```bash
./gradlew testDebugUnitTest      # NFC exchange, compression, import/export, recipe scanning
./gradlew verifyPaparazziDebug   # screenshots of every screen (app/src/test/snapshots)
./gradlew recordPaparazziDebug   # re-record screenshots after changing the look
```

## Licenses
Fonts: [Caveat](https://github.com/googlefonts/caveat), [Patrick Hand](https://fonts.google.com/specimen/Patrick+Hand) and [Atkinson Hyperlegible](https://www.brailleinstitute.org/freefont/) under the SIL Open Font License, and [Special Elite](https://fonts.google.com/specimen/Special+Elite) under the Apache License 2.0 (see `licenses/`).
