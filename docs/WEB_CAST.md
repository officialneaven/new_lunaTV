# Web Cast

## Luna TV Manager 4

Build the personal TV APK with `:app:assembleManager` and the phone with `:sender:assembleLocal`. Both keep the local signing identity and disable Android app debugging. The TV variant keeps the Web Cast 3 application ID and the restricted AirMouse ticket provider. Preserve the original signing key when installing an upgrade.

Select the Luna logo on Home or open Settings → General → Luna TV Manager. The panel shows available system RAM, live WebViews, advertised hardware decoder limits and shortcuts to launchable TV apps. Decoder values describe supported size and frame-rate pairs. A dash means unverified. Actual playback may differ. Opening another app ends a live Web Cast. The AirMouse service on the phone uses a separate connection.

Automatic adjusts the tab budget with available memory. Performance can retain three live tabs. Cinema prioritizes video. Eco limits animation and checks fullscreen playback less often. Split view protects both panes. The sleep action asks for confirmation and only releases eligible background WebViews in Luna. Dynamic pages and unfinished forms may lose changes. Reopen suspended pages from Tabs. A renderer failure returns the user to Tabs for manual recovery.

Settings → Video → Video statistics adds resolution and dropped frames to the fullscreen controls when the player reports them. Live screen sharing checks sender pressure every five seconds. Two consecutive CPU or bandwidth limitations reduce the output cap by one step. Six unrestricted samples raise it again. The caps are 1440, 1200 and 960 pixels on the long edge at up to 30, 24 and 18 fps respectively. Missing measurements keep the current setting.

## AirMouse for Luna Mobile 2.3

Install the local Android phone build over 2.0 using the same signing key. Tap the mouse next to Cast on Home, or choose AirMouse from the menu. This separate flow on Android 10+ needs a TV supporting Wireless debugging and UHID. It works independently of the TV browser. Do not pair a shared or untrusted TV. ADB authorization is much broader than mouse input.

1. On the TV, open Developer options → Wireless debugging → Pair device with pairing code. On the phone, check or enter the address and port in that dialog and type the six digits. Cast QR codes and PINs do not authorize this feature.
2. Check the address on the **main** Wireless debugging screen and select it on the phone. The connection port differs from the pairing port. Refresh if necessary. Discovery only considers local TLS services. Manual entry supports private IPv4 addresses. The first connection trusts the selected endpoint on the paired IP. A changed server key can require fresh pairing after a restart.
3. Slide to move, tap to click, or use two fingers to scroll. Turn on AirMouse to steer with your wrist. The speed slider affects both modes. Back and switching apps preserve the connection. Tap the notification to return. The red disconnect button ends the session. Android, TV and network interruptions can still stop it.
4. To revoke access, forget Luna-AirMouse on the TV as well as forgetting the TV on the phone. Turn off Wireless debugging when finished.

The floating window icon enables an optional overlay after Android grants permission. Leave AirMouse, drag the bubble to position it and tap it to open the controls. The panel collapses after 30 seconds of inactivity. A collapsed bubble uses no motion sensors. The service holds no wake lock and checks an idle mouse connection every 45 seconds.

The grid opens TV Task Manager for the primary TV user. It lists eligible running apps and estimated RSS, including a small set of optional preinstalled apps. Shared memory can count more than once. Refresh manually. Confirm a single app to force-stop it. Playback and unsaved work may be lost. This feature never uninstalls packages.

To reuse AirMouse pairing, update the personal TV APK to Web Cast 3. Keep Luna open and unlocked on the TV with Phone remote enabled. With AirMouse connected, choose the AirMouse TV in Cast on the phone. The TV issues a single-use ticket valid for 15 seconds via its shell-only provider. The original QR and PIN methods remain available. The browser still uses local HTTP. Use a trusted network.

Use the locally built **Luna TV Manager** TV app (previously **Luna · Web Cast**). Its data and signing identity are separate from the release browser. Keep it in the foreground. Use only on trusted Wi-Fi.

## Send from Android

Luna Mobile 2.0 installs over Web Cast 1.1 when signed with the same key. Keep the existing install. The browser starts on Luna Home. Tap the search pill or a site, use the bottom controls for history, favourites, a new tab, the tab grid and the menu. The menu offers private tabs, split view, find, reading mode, profiles and settings. Tap the controls beside a domain to change its zoom, dark mode, desktop layout and filters. Touch either pane to focus it. Pinch to zoom normally. The mobile app shares the TV source through `:lunaCore` and uses a touch layout instead of the TV focus and pointer screens.

For local installation on Windows, place Web-Cast-Android.apk and SHA256SUMS.txt (digest, two spaces, filename) in a WebCast folder next to the repository. Run npm ci in tools/web-cast, then run Install Android QR.cmd. The camera on the phone opens a one-download link on the laptop's Wi-Fi interface. Only the APK is served, on a random path, for ten minutes or until the first completed download. Close the command window to stop. This is HTTP for trusted networks only. Verify the APK digest independently or transfer by USB. This code is separate from the TV pairing code. The helper never adjusts firewall settings.

1. The Android app starts in its browser. Use the address field without a TV, or open Settings → Phone remote on the TV. In the mobile browser choose Pair TV → Scan TV QR. Camera permission is only needed for QR. A standard camera opens the simpler web remote.
2. Alternatively enter the displayed IPv4 address, port (8765–8775) and PIN. This is the app port, unrelated to ADB.
3. Share text from another browser to Luna Mobile, choose regular tabs under Cast, or paste one HTTP(S) address per line. Up to eight tabs total fit on TV, with existing tabs preserved. Send two different addresses with the split button to view both.
4. Enter an address and swipe up with two fingers in a page. The app sends that page and follows vertical scroll while the same address is visible. Tap the status strip to unlink. Opening a new URL ends the link. The Split button adds another pane, stacked in portrait or side by side in landscape. Send to TV shares both panes. Pages with nested scrollers, redirects or dynamic layouts may not align.
5. For exact screen motion choose live sharing on Android 14 or later, then select a **single browser app** in the system picker. Cancel if only full-screen capture is offered. Everything visible in that app will be shown including changes of tab. Protected content can be blank. Stop with the Android capture control, the sender's Stop button or Back on the TV.

## Continue from TV to Android

Keep the mobile browser in the foreground after QR pairing. The manual PIN works for sending to the TV only. On the TV, open a regular web page in a personal profile. Use Menu (or long Back) → Phone to return the focused pane. If several phones are present, select one by its local IP. Alternatively, swipe down with two fingers in the destination pane on the phone or tap Get page. Confirm Send on the TV, then Continue on the phone. The current address and approximate vertical reading progress are transferred once. An already open matching page is repositioned without reloading. Video playback time, form fields and authenticated browser state are not synchronized.

## Send from a laptop

Run tools/web-cast/Web Cast.cmd with Node 22 on Windows, or run node local.mjs in that folder and open http://127.0.0.1:18765 in Chrome or Edge. The helper listens only on loopback. Close the console when finished. Pair with the TV address and PIN. Paste links or share one browser tab through the browser picker. Keep the sender page open while live.

To select from a list of open tabs, load tools/web-cast/extension as an unpacked extension in Chrome or Edge. Click its toolbar icon and allow the TV origin when pairing. The tab selector requests tab access separately. Private tabs are excluded. No background history collection.

## Scope and privacy

Link handoff opens URLs on the TV with its own sign-in state. It does not copy cookies, passwords or form fields. URLs may themselves contain secrets. Do not send sensitive links. Normal TV tabs may appear in history. Local HTTP carries commands, URLs, credentials and WebRTC signaling. The QR ticket expires after 90 seconds or one exchange and is hidden when leaving pairing settings. Scanned sessions expire after eight hours at most, on stopping the TV remote server or changing the PIN. Manual PIN access remains available. Use New PIN to revoke previous access. The live path is video only and uses WebRTC with no external ICE servers. Wi-Fi client isolation and firewalls may prevent connections.

## Development

Build the optimized local upgrade with `:sender:assembleLocal`. The APK in `sender/build/outputs/apk/local` uses this machine's Android debug key while disabling app debugging. Keep the key for subsequent local upgrades. This is a personal build. The TV APK is unchanged by installing this build. Run `:sender:testDebugUnitTest` to exercise touch browsing and the handoff protocol against a simulated receiver. Robolectric writes UI samples to `sender/build/reports/mobile`.

Use JDK 17 and Android SDK 36 with build tools 35. Gradle tasks: :app:assembleDebug :sender:assembleDebug :app:testDebugUnitTest :sender:testDebugUnitTest :sender:lintDebug. Local debug builds use the machine's Android debug signing configuration. Keep that key private for updates. Run npm ci and npm test in tools/phonepage-test and tools/web-cast. The latter uses local Edge or CHROME_PATH and synthetic video frames. This does not exercise a real Android camera, projection picker, TV decoder or physical remote.
