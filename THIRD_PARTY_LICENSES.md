# Licences

## Kith's own code

No licence has been granted for the Kith source code. It is public to read, but
all rights are reserved. If you want to reuse it, ask first.

The seven bundled fonts are the exception described below: they are third-party
works under the SIL Open Font License.

## Fonts (SIL Open Font License 1.1)

These files are bundled in `app/src/main/res/font/` and their full licence texts
ship inside the app at `app/src/main/assets/font-licenses/`.

| Font | File | Licence |
| --- | --- | --- |
| Pacifico | `pacifico_regular.ttf` | SIL OFL 1.1 |
| Great Vibes | `great_vibes_regular.ttf` | SIL OFL 1.1 |
| Dancing Script | `dancing_script.ttf` | SIL OFL 1.1 |
| Quicksand | `quicksand.ttf` | SIL OFL 1.1 |
| Lora | `lora.ttf` | SIL OFL 1.1 |
| Inter | `inter.ttf` | SIL OFL 1.1 |
| JetBrains Mono | `jetbrains_mono.ttf` | SIL OFL 1.1 |

The OFL allows bundling and redistribution, including in closed-source apps, as
long as the licence text travels with the font and the fonts are not sold on
their own.

## Runtime libraries

| Component | Licence |
| --- | --- |
| AndroidX: Core, Activity, Lifecycle, Navigation, Compose, CameraX, Media3, WorkManager | Apache License 2.0 |
| Firebase: Auth, Firestore, Messaging, App Check | Apache License 2.0 |
| Kotlin standard library and coroutines | Apache License 2.0 |
| OkHttp | Apache License 2.0 |
| Gson | Apache License 2.0 |
| Coil | Apache License 2.0 |
| Material Icons Extended | Apache License 2.0 |
| Credential Manager (`androidx.credentials`) | Apache License 2.0 |
| Google ID helper (`com.google.android.libraries.identity.googleid`) | Apache License 2.0 |
| Google Play services auth, Play Integrity, App Check debug provider | Google SDK terms; see the POM and the Android SDK Licence |

Apache 2.0 requires keeping the copyright and licence notices with the
distribution. The AAR metadata carries them; if Kith is ever submitted to a
store, add an in-app open-source licences screen generated from the dependency
metadata.

## Test-only libraries

| Component | Licence |
| --- | --- |
| JUnit 4 | Eclipse Public License 1.0 |
| Truth | Apache License 2.0 |
| Robolectric | MIT License |
| AndroidX Test | Apache License 2.0 |
| kotlinx-coroutines-test | Apache License 2.0 |

Test libraries are not part of the shipped APK.

## Policy and marketing pages

`firebase/public/*.html` are original text for this project. No third-party
content is embedded.

## If you fork Kith

- Keep the font licence files.
- Keep the Apache notices for AndroidX, Firebase, Kotlin, OkHttp, Gson and Coil.
- Replace the Firebase project, Drive OAuth client and signing key. Never reuse
  the original ones.
