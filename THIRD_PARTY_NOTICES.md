# Third-party notices

Luna Browser itself is released under the [MIT License](LICENSE). It builds on the following software and
data. Each remains under its own license.

## Libraries linked into the app

The AirMouse preview uses [libadb-android 3.1.1](https://github.com/MuntashirAkon/libadb-android/tree/3.1.1) (Apache-2.0 option and file-specific notices), [Conscrypt Android](https://github.com/google/conscrypt) (Apache-2.0 and bundled notices), [spake2-android](https://github.com/MuntashirAkon/spake2-java) and [Bouncy Castle](https://www.bouncycastle.org/about/license/). See the linked projects for their respective licenses and source.

The optional desktop installation helper uses [node-qrcode](https://github.com/soldair/node-qrcode) under the MIT license.

| Component | License |
|---|---|
| [WebRTC SDK for Android](https://github.com/webrtc-sdk/android) | WebRTC BSD and bundled third-party licenses |
| [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded) in the sender | Apache-2.0 |
| [Jetpack Compose](https://developer.android.com/jetpack/compose), AndroidX (core, activity, webkit, profileinstaller) | Apache-2.0 |
| [Kotlin](https://kotlinlang.org/) standard library and [kotlinx.coroutines](https://github.com/Kotlin/kotlinx.coroutines) | Apache-2.0 |
| [Coil](https://coil-kt.github.io/coil/) (image loading) | Apache-2.0 |
| Material Icons (Google) | Apache-2.0 |
| [ZXing](https://github.com/zxing/zxing) core (QR code encoder for phone pairing) | Apache-2.0 |

Test-only: [JUnit 4](https://junit.org/junit4/) (EPL-1.0) — not shipped in the APK.

Luna renders web pages with the device's **Android System WebView** (Chromium); it does not bundle a browser engine.

## Filter lists (downloaded at run time, not redistributed)

| List | License |
|---|---|
| [EasyList](https://easylist.to) | GPL-3.0 or CC BY-SA 3.0 (dual-licensed) |
| [ABPVN](https://abpvn.com) (`abpvn.txt` and the hosts list) | GPL-3.0 |

Luna **downloads** these lists from their maintainers' servers when the user enables them and refreshes them
daily. They are **not** part of this repository or of the APK, so Luna's MIT license is unaffected. If you
redistribute a build that bundles a copy of a list, you must comply with that list's license.

The bundled `app/src/main/assets/filters/luna.txt` is Luna's own work (MIT) and uses the common Adblock Plus
filter syntax, which is an open format.

## Network requests the app makes

Documented in the README under [Privacy](README.md#privacy).

## Sample content used in screenshots

The screenshots in `docs/screenshots/` show Wikipedia pages (text CC BY-SA 4.0) about the Blender Foundation open
movies and the movies' own artwork, used for illustration only:

| Work | Credit |
|---|---|
| *Big Buck Bunny* | © Blender Foundation, <https://peach.blender.org>, CC BY 3.0 |
| *Elephants Dream* | © Blender Foundation, <https://orange.blender.org>, CC BY 2.5 |
| *Sintel* | © Blender Foundation, <https://durian.blender.org>, CC BY 3.0 |
| *Tears of Steel* | © Blender Foundation, <https://mango.blender.org>, CC BY 3.0 |
| *Caminandes*, *Cosmos Laundromat* | © Blender Foundation / Blender Institute, CC BY |

Some Wikipedia images are hosted under that site's own fair-use or licence terms; if you believe an image should not
appear here, open an issue and it will be replaced.

## Fonts and artwork

The Luna logo, banner and store graphics are the project's own work. Their text is set in **Roboto** (SIL OFL 1.1 /
Apache-2.0, © The Roboto Project Authors).
