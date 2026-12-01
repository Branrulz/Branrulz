# Putting Recipe Box on Google Play: step by step

Everything you need to paste or upload is in this folder:
- `listing.md`: all the store text
- `images/`: the icon, feature graphic and screenshots
- `app-release.aab`: the upload file (sent separately; it isn't kept in git)

Google changes Play Console's menus now and then. If a button has moved, look for the same words nearby.

---

## 1. Create the app
On the **Create app** page:
| Field | Answer |
|---|---|
| App name | `Recipe Box: Recipe Cards` |
| Default language | English (United States) |
| App or game | **App** |
| Free or paid | **Free** (this can't be changed to paid later) |
| Declarations | Tick both: the Developer Program Policies and US export laws |

Click **Create app**.

## 2. Set up your app (Dashboard → "Set up your app")
Work down the list. Each item opens a short form.

**App access:** *All functionality is available without special access* (no logins).

**Ads:** *No, my app does not contain ads.*

**Content rating:** start the questionnaire.
- Email: your support email. Category: **All other app types**.
- Violence, sexuality, language, drugs, gambling: **No** to all.
- *Do users interact or exchange content?* Cards are only exchanged **in person, phone to phone, over NFC**: there's no online chat, accounts or public sharing. Answer the online-interaction questions **No**, and if a question asks about sharing content with other users in general, it's reasonable to answer **Yes** and say "Users can share recipe cards directly with nearby people by tapping phones (NFC); no online sharing."
- *Does the app share the user's current location?* **No**.
- Save, then **Submit**. You should get an "Everyone" / "3+" rating.

**Target audience and content**
- Target age groups: **18 and over**, or **13–15, 16–17 and 18+**. Avoid the under-13 groups; choosing them brings in Google's extra Families rules.
- *Could your app unintentionally appeal to children?* **No**.

**News apps:** No. **COVID-19 apps:** not a COVID app. **Government apps:** No. **Financial features:** none. **Health:** none.

**Data safety:** this one has the most questions. Recipe Box itself collects nothing, but Google's ML Kit (used for scanning) sends Google some technical information ([Google's disclosure](https://developers.google.com/ml-kit/android-data-disclosure)), so declare it:
- *Does your app collect or share any of the required user data types?* **Yes**
- *Is all of the user data collected by your app encrypted in transit?* **Yes**
- *Do you provide a way for users to request that their data is deleted?* **No** (Recipe Box holds no user data; uninstalling removes everything on the phone)
- Data types to tick:
  - **App info and performance → Diagnostics**
  - **Device or other IDs** (ML Kit uses Firebase installations for its settings)
- For each one: **Collected: Yes. Shared: No. Processed ephemerally: No. Required (users can't turn it off). Purpose: Analytics** (and **App functionality** for Device or other IDs).
- Don't tick photos, files, contacts or location. Recipe Box only uses photos on the phone and never sends them anywhere, so Google doesn't count that as "collected".
- Before submitting, read Google's ML Kit disclosure page above. If it lists anything else for **text recognition**, add that too.

**Privacy policy:** paste the URL from `listing.md`.

## 3. Store listing (Grow → Store presence → Main store listing)
- App name, short description, full description: copy from `listing.md`.
- **App icon:** `images/app-icon-512.png`
- **Feature graphic:** `images/feature-graphic-1024x500.png`
- **Phone screenshots:** all six `images/screenshot-*.png`, in order.
- Tablet screenshots are optional; skip them for now.
- **Save**.

**Store settings** (same menu): category **Food & Drink**, your contact email. **Save**.

## 4. Closed test (required for new personal accounts)
Google requires **12 or more testers, opted in for 14 days in a row** before you can apply for production. Organization accounts may be exempt; Play Console will tell you.

1. **Test and release → Testing → Closed testing → Create track** (or use the "Alpha" track).
2. **Testers:** create an email list with at least 12 people's Google account emails (family and friends with Android phones). More than 12 is safer, in case someone drops out.
3. **Create new release:**
   - Play asks about **Play App Signing**: accept Google's default (Google keeps the app's signing key; your file is the *upload key*).
   - Upload **`app-release.aab`**.
   - Release name: `1.0 (1)`. Release notes: from `listing.md`.
   - **Next → Save → Send for review / Start rollout to Closed testing.**
4. Countries: pick where your testers live (or all).
5. Google reviews it (often a few days for a first app). Then copy the **opt-in link** from the Testers tab and send it to your testers. They must open it, tap **Become a tester**, then install from Play.
6. After **14 days** with 12+ testers still opted in, the Dashboard shows **Apply for production**. Answer the questions about your test, and once approved, create a **Production** release with the same (or a newer) `.aab`.

## 5. Updates later
Every new upload needs a higher `versionCode` (in `app/build.gradle.kts`) and must be signed with the **same upload key**. Ask Claude to "make a new Play release" and bring your upload key file and password.

---

### Keep these safe
- **Upload key file** `northstar-recipebox-upload.jks` and its **password**. Store them in a password manager or another safe place, not in email or on GitHub. If you lose them, Google can reset your upload key (Play Console → Test and release → App integrity), but it takes a few days.

### Your test installs
The version you installed earlier was a test build with a different ID (`com.branrulz.recipebox`), so the Play version installs **alongside** it, as a separate app. To move your cards over: in the old app, **Settings → Back up your cards**; in the new one, **Import → Open a recipe file**. Then uninstall the old one.
