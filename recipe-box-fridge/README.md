# Recipe Box for Samsung Family Hub 🧊🗂️

The note-card recipe box on the fridge door, built as a **Tizen web app** for Samsung Family Hub refrigerators.

## What it does
- **Your recipe cards, big:** the same lined index cards, sized for a portrait fridge screen and readable from across the kitchen. Wider screens get 3 columns.
- **Tap to check off ingredients** while you gather them.
- **Tap the folded corner** to flip a card to its directions.
- **👩‍🍳 Cooking mode:**
  - One step at a time in huge writing, with **◀ Back / Next ▶** buttons. You can also swipe.
  - The ingredient list can sit beside the steps.
  - The screen stays on while you cook.
- **Kitchen timers found in the recipe:** a step like "Simmer 30 minutes" gets a **⏱ Start 30 min timer** button.
  - Running timers show at the top of every screen.
  - When one finishes, the fridge beeps and shows a big **⏰ time's up** message.
  - For a range like "9 to 11 minutes", it times the shorter one so you check early.
- Write, edit and delete cards with the fridge's on-screen keyboard, and search by category.
- Cards show who they came from ("✉ From Grandma Jo"), using the same format as the [Android app](../recipe-box-android/).

## Try it without a fridge
Open `index.html` in Chrome, and use developer tools' device mode at **1080 × 1920** to see the fridge layout.

## Getting it onto a Family Hub
Samsung only installs Family Hub apps through its **partner program**:

1. Sign in at [developer.samsung.com/family-hub](https://developer.samsung.com/family-hub) and submit the **Partnership Request**.
2. Read **Get Started** (visible once signed in). Update `config.xml` with anything Samsung requires, such as the profile, the `required_version` and the app/package IDs they assign. Each place to check is marked in the file.
3. Install **Tizen Studio**, then create a **Samsung certificate profile** in Certificate Manager.
4. Test on a virtual fridge with **Remote Test Lab**, then on a real one if Samsung allows it.
5. Package and sign the app:
   ```bash
   ./build.sh                                 # unsigned RecipeBox.wgt, to check the contents
   tizen package -t wgt -s <your-profile> -- .    # signed package, with the Tizen CLI
   ```
6. Submit it through Samsung's process for partners.

## Built for older fridges too
Family Hub fridges from different years run different browser engines, so this app avoids newer web features:
- **JavaScript:** no `?.`, `??`, object spread or `Object.fromEntries`.
- **CSS:** no flex `gap`, `aspect-ratio`, `inset` or `clamp()`.

It does use CSS Grid, which needs roughly Chrome 57 or newer. The Tizen back key goes back a screen, and the screen is kept awake through Tizen's power API (the `power` privilege in `config.xml`).

## Syncing with your phones
Tap **📱 Link a phone** on the fridge to get an 8-character code. On the phone, choose **⋯ → Link to fridge** and type it. After that, the recipe box stays in step both ways through the [sync service](../sync-server/), including cards that arrived by tapping phones or were scanned from photos and PDFs on the phone.

First deploy the sync service, then put its address in `js/config.js`. Until then, the fridge works on its own.

## Files
- `config.xml`: Tizen app settings
- `index.html`: all screens
- `css/fridge.css`: the look and the screen-size scaling
- `js/store.js`: saving cards, using the same format as the other versions
- `js/app.js`: the desk, open card, editing, timer bar and clock
- `js/cook.js`: cooking mode and keeping the screen on
- `js/timers.js`: finding times in steps, countdowns and the alarm
- `js/sync.js`, `js/config.js`: linking phones and syncing cards
- `fonts/`, `licenses/`: Caveat and Patrick Hand, under the SIL Open Font License
