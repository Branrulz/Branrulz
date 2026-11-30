# Recipe Box 🗂️

A recipe app styled like a box of handwritten index cards.

## Run it
Open `index.html` in any modern browser. It needs no install and no build step.

## Features
- Recipes sit on a wooden desk as lined 3×5-style index cards, each with a strip of tape and a slight tilt
- Click a card to open it. Press **⤢ Expand** (or the F key) to make it fill the screen with bigger text; the app remembers your choice. The front lists the ingredients and the back has the directions and notes. Tap the folded corner at the bottom right to **flip** it (double-clicking the card works too)
- Write new cards or edit existing ones, with 5 card colors to choose from
- Search across titles, ingredients and directions, and filter by category
- Print a single card, front and back
- Recipes are saved in your browser (localStorage)
- **Export** saves every card to one `.json` file, for backups or moving to another device
- **Export card** (on an open card) saves just that recipe, so you can send it to someone
- **Import** loads either kind of file. New cards are added; if a card is already in your box, you're asked before it's replaced with the imported copy

## Trading recipes between phones
1. The sender opens a card and taps **📤 Send**. The card turns into a QR code.
2. The receiver taps **📲 Receive** to open their camera.
3. Hold the phones together, the sender's screen facing the receiver's camera. The recipe comes across and the receiver taps **Add to my box**.

The camera only works when the app is opened from a web address (`https://…`), not from a file on the phone. When the app is hosted, the receiver can also just point their normal camera app at the code.

## Files
- `index.html`: page layout and dialogs
- `styles.css`: index-card look, flip animation, print styles
- `app.js`: storage, rendering, add/edit/delete, search, import/export
- `trade.js`: send/receive between phones with QR codes
- `vendor/`: QR libraries ([qrcode-generator](https://github.com/kazuhikoarase/qrcode-generator), MIT; [jsQR](https://github.com/cozmo/jsQR), Apache-2.0)
