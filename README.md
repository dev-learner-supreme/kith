# Kith

A camera-first way to share small moments with the handful of people who actually matter.

No feed. No chat. No strangers. You take a dual-camera photo or a three-second clip, add a caption
if you feel like it, and it lands with your people.

Kith is an invite-only Android app: Kotlin, Jetpack Compose, Material 3, and zero web dashboard
to babysit.

## The idea

Most social apps are built to keep you scrolling. Kith is built to get you out of it. Open the app,
capture something, send it to a friend or a group, close the app. That is the whole loop.

- One photo from the rear camera, the front camera, or both. Rear is the default so a selfie is
  never forced; a camera-switch button flips lenses and a centered PiP chip toggles dual-camera
  capture. The choice is remembered.
- Both uses CameraX concurrent mode, with an automatic sequential fallback on phones that cannot run
  both cameras at once.
- Pinch the viewfinder to zoom; the zoom is applied to both lenses in Both mode.
- Three-second videos, with the front-camera reaction only when Both is selected.
- Short captions, 120 characters, styled and placed right on the photo.
- One-tap reaction badges a day later, no threads, no typing.
- Memories bubbles for every friendship and every group, so the history stays warm.

## The caption studio

Captions are not a text box bolted under the photo. They live on the photo:

| Control | Behaviour |
| --- | --- |
| Drag | Move the caption anywhere on the media |
| Pinch | Resize from 60% to 220% |
| Twist | Rotate to any angle |
| Tap | Reopen the caption for editing, no pencil icon needed |
| Colour | Any text colour from hue, saturation and brightness sliders |

Seven real typefaces, four softer and three cooler, all bundled under the SIL Open Font License:

| Soft | Neutral |
| --- | --- |
| Blush (Pacifico) | Classic (Lora) |
| Bubble (Great Vibes) | Clean (Inter) |
| Script (Dancing Script) | Type (JetBrains Mono) |
| Rounded (Quicksand) | |

Bold, italic, underline and a real two-layer glow are available in the style sheet, which previews
every choice with your own caption text before you commit to it.

Placement, font, emphasis and glow travel with the snap as encrypted metadata. They are never baked
into the pixels, so the original photo stays untouched.

## How sending works

Kith avoids a server-side inbox on purpose. The entire backend fits on the Firebase free plan.

1. The snap is packed into a zip: `manifest.json` plus the media.
2. A random 256-bit content key encrypts the zip with AES-256-GCM.
3. That content key is wrapped once per recipient: the friendship passphrase, kept in a Keystore-backed
   vault on the sender's phone, derives a key with PBKDF2-HMAC-SHA256 (310,000 iterations) and
   encrypts the content key with AES-256-GCM.
4. The encrypted bundle goes into the sender's own Google Drive, inside a single `Kith/` folder the
   app creates with the narrow `drive.file` scope, and the blob is made link-readable so the
   recipient's app can fetch it.
5. Firestore only carries metadata: who sent what, to whom, and where the blob lives.

Nobody, including the Firebase project owner, can read the media without the friendship passphrase.
Every user brings their own Drive, so there is no shared storage bill and no central honeypot.

Two deliberate tradeoffs are documented here rather than hidden:

- The encrypted blob is made link-readable in Drive so a recipient using the narrow `drive.file` scope
  can download it. Google can see the ciphertext and file metadata, never the plaintext.
- Decrypted bundles are cached for fast re-opening, but encrypted with an AES-256 key held in the
  Android Keystore, limited to seven days, and cleared on sign out.

## Project layout

```
app/                          Android app (Kotlin, Compose, Material 3)
  src/main/java/com/arun/kith
    data/                     models, repository, Firestore and Drive access
    crypto/                   bundle codec, envelope encryption, key wrapping
    ui/                       theme, motion, screens, caption studio
    ui/caption/CaptionEditor.kt   the caption studio
  src/main/res/font/          seven bundled OFL typefaces
  src/main/assets/font-licenses/  the matching OFL licence texts
  src/test/                   domain, crypto and Robolectric UI tests
firebase/                     Firestore rules and indexes, Spark-plan only
.github/workflows/            signed release build on version tags
```

## Build and test

You do not need Firebase to compile or run the tests. Without `app/google-services.json` the app
falls back to an in-memory repository in local preview mode.

```bash
./gradlew testDebugUnitTest assembleDebug
```

The UI tests render the real Compose tree with Robolectric and write screenshots, animation frame
sequences and contact sheets so motion and layout can be reviewed without a phone.

## Wiring it up for real

1. Create a Firebase project (the free Spark plan is enough) and drop `google-services.json` into
   `app/` (it is gitignored).
2. Turn on Google Sign-In, add your release certificate fingerprints, and allowlist people under
   `allowlist/{lowercase-email}`.
3. Enable the Google Drive API, and add `https://www.googleapis.com/auth/drive.file` to the OAuth
   consent screen.
4. Deploy `firebase/firestore.rules` and `firebase/firestore.indexes.json`.
5. Enable Firebase App Check for the project, register the Android app, and turn on Play Integrity.
   Debug builds use the App Check debug provider: copy the debug token from Logcat and register it
   under App Check > Apps > Manage debug tokens. Turn on enforcement for Firestore once tokens are
   flowing.
6. For releases, create a public `kith-releases` repo for `version.json` and the signed APK, then set
   the keystore and release-repo secrets described in the workflow.

## Security notes

- Media is encrypted before it leaves the device; Drive only ever stores ciphertext.
- Keys and passphrases stay in the Android Keystore.
- Firestore rules are deny-by-default and checked in version control.
- Crash and error reports land in a write-only `diagnostics` collection: app
  version, device model, stack trace and the last few in-app breadcrumbs. Email
  addresses are redacted before upload, no captions, media or encryption material
  are ever included, and the app itself cannot read the collection back. Reports
  are queued on disk first, so a crash that kills the process is uploaded on the
  next launch.
- In-app updates trust the Android package signature. The SHA-256 in
  `version.json` catches corrupt downloads, but the signing certificate is the
  real authenticity check.
- `google-services.json`, keystores and `local.properties` are gitignored on purpose. Do not commit
  them, even to a private repo.

## Licences

Kith's own source is public to read but not licensed for reuse; all rights are reserved. The
bundled fonts are under the SIL Open Font License 1.1. The dependency-by-dependency inventory is in
[THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).

## Fonts

Bundled under the SIL Open Font License 1.1. The full licence text for each typeface is in
`app/src/main/assets/font-licenses/`.

Pacifico, Great Vibes, Dancing Script, Quicksand, Lora, Inter and JetBrains Mono, all from the
Google Fonts project.

## Status

Early and opinionated. The next stop is the first invite-only release, then in-app updates so a new
build can reach the people already using Kith without a trip to the Play Store.
