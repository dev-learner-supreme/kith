# Releasing Kith

## Signing

The release key lives outside the repository:

```
~/keystores/kith-release.jks
```

The repository root has a gitignored `keystore.properties` with its passwords.
Both are permissions 600. **Back them up now.** If the key is lost, existing
testers cannot update; they would have to uninstall and lose their local snap
cache and saved shared passwords.

The certificate fingerprints are:

- SHA-1: `41:27:60:21:CC:06:98:85:C3:0C:35:86:28:EA:91:53:9C:65:0A:E6`
- SHA-256: `4D:A1:E2:C4:9A:9C:A1:AF:8D:B3:E9:0A:F8:B5:6B:F0:F8:2A:F5:8F:34:91:2B:92:C9:D1:9A:62:5F:73:C5:AF`

Both are registered on the Firebase Android app for Google Sign-In and App
Check. The release APK is signed with this key; never publish a debug-signed
build as a release.

## Build

```bash
./gradlew assembleRelease --no-parallel --max-workers=1 \
  -Dorg.gradle.jvmargs='-Xmx1536m -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8'
```

The APK is at `app/build/outputs/apk/release/app-release.apk`. Verify it:

```bash
$ANDROID_HOME/build-tools/36.0.0/apksigner verify --print-certs \
  app/build/outputs/apk/release/app-release.apk
sha256sum app/build/outputs/apk/release/app-release.apk
```

The certificate SHA-256 must match the fingerprint above.

## Firestore rules

Rules are tested against the Firebase Rules API before every deploy. The test
runner needs no emulator and no npm packages, only an owner account:

```bash
python3 firebase/rules_tests.py --project kith-arun \
  --account arunraobalappa@gmail.com
```

Deploy them with:

```bash
cd firebase
firebase deploy --only firestore:rules --project kith-arun
```

If the Firebase CLI's pre-deploy check fails with HTTP 403 on
`projects.test` (a quota-project permission issue), create a ruleset and
patch the `cloud.firestore` release through the Rules API with the same
access token; `firebase/rules_tests.py` already shows the request shape.

## App Check before testers install

Kith is distributed outside Google Play, so the default Play Integrity policy
would reject every sideloaded build.

Linking the Play Integrity API to a Google Cloud project is done in Google Play
Console, which needs a Play Console developer account (US$25 one-time, no annual
fee).

Android developer verification is a separate, newer gate. The free Android
Developer Console limited-distribution account
(`android.google.com/developerconsole`) is a closed-beta channel: up to 50
devices, each authorised individually. That does not match an "anyone with an
invite can install" model, because every new tester's device must be added
manually. It also does not provide the Play Integrity Cloud-project link that
App Check enforcement needs.

Options:

- **Closed beta, 50 devices or fewer:** free limited distribution; keep App Check
  unenforced; rules and the allowlist still protect data.
- **Invite-based installs at any scale, outside Play:** full distribution in the
  Android Developer Console (US$25 one-time, unlimited installs).
- **Invite-based installs plus enforced App Check (or Play later):** Play Console
  (US$25 one-time). Play Console can complete verification for apps distributed
  outside Play and provides the Play Integrity link.

Do not pay for both Android Developer Console full distribution and Play Console.
Decide which one fits before authorising devices or registering the package.

1. Google Play Console: create the app entry `com.arun.kith` if it does not
   exist, then Play Integrity API -> Link Cloud project -> `kith-arun`.
2. Firebase Console -> App Check -> Apps -> three-dot menu for `com.arun.kith`.
   Set the advanced settings for **exclusively outside Google Play**:
   - `PLAY_RECOGNIZED` required: off
   - `LICENSED` required: off
   - Minimum device integrity: **Device integrity**
3. Confirm the release SHA-256 above appears for the app.
4. Install the signed APK on a test phone (fresh install; it cannot replace a
   debug-signed build) and watch App Check -> APIs -> Firestore metrics.
5. Only when verified requests dominate, enable App Check enforcement for
   Firestore. Keep it off until then, or testers will be locked out.

Debug builds use the debug provider. Copy the token from Logcat tag
`AppCheckDebug` and register it under App Check -> Apps -> Manage debug tokens.
The debug token is not needed in the release APK.

## Current beta decision: free limited distribution

Kith is in closed beta for 5–10 friends, so the free Android Developer
Console limited-distribution account is the chosen route.

1. Confirm the package key is the **release** certificate. The console must show
   the SHA-256 from the top of this file (`4D:A1:...:C5:AF`). If it shows another
   key, choose **Add key** on the package page and add the release SHA-256. The
   release APK cannot verify against a different certificate. Wait for both the
   package and the key to change from **In review** to **Registered**.
2. Android Developer Console -> Devices -> Add device.
3. Scan the QR code on the tester's phone, or share the generated link. The
   tester authorises the device and sends back the code; enter it and add the
   device. Repeat for each tester (up to 50 across the account).
4. Send the signed APK. Authorised devices can install the registered package.
5. App Check stays **unenforced**: there is no Play Integrity Cloud-project link
   without Play Console. Do not enable enforcement, or testers will be locked
   out. The rules and the allowlist still protect data.
6. In-app updates work normally once `kith-releases` has `version.json` and the
   APK. Updates are signed with the same release key and install over 0.1.2.

If this grows beyond 50 devices or needs enforced App Check, move to full
distribution or Play Console (one-time US$25); do not pay for both.

## Publishing to the updater

The in-app updater reads:

```
https://raw.githubusercontent.com/dev-learner-supreme/kith-releases/main/version.json
```

For the first release:

```bash
gh repo create dev-learner-supreme/kith-releases --public
gh release create v0.1.0 kith-v0.1.0.apk \
  --repo dev-learner-supreme/kith-releases \
  --title "Kith 0.1.0" --notes-file release-notes.md
```

Then commit `version.json` to the `main` branch of `kith-releases`. The file must
contain `versionCode`, `versionName`, `apkUrl`, the SHA-256 of the exact APK
uploaded to that release, `"releaseNotes"` (as a string, e.g. `""` or a summary),
and `"mandatory": false`. Do not omit `"releaseNotes"` in `version.json`: `0.1.2`
and `0.1.3` clients parse the manifest with Gson, which bypasses Kotlin default
values and leaves omitted string fields `null` at runtime.

A prepared payload for 0.1.0 is in `~/Documents/kith-release-0.1.0/`.

## Version bump

Before a new release, raise `versionCode` and `versionName` in
`app/build.gradle.kts`, rebuild, update `version.json`, and only then publish the
new APK. Testers' updates are refused when the version code is not higher.

## Known limits

- A release APK cannot install over a debug build with the same application id.
  Uninstall first; local shared passwords and snap cache do not survive.
- The signing key is the update chain. Keep the backup offline.
- App Check must be verified on a sideloaded release before enforcement.
