# Privacy policy

**Luna TV Manager 4 and Luna Mobile 2.3.** The TV dashboard reads available memory, advertised hardware video capabilities and installed TV launcher entries on the device. Labels and icons stay in memory for the dashboard. Opening another app leaves Luna and stops an active Web Cast. The mode and video statistics setting are device preferences. Tab suspension can retain a scroll offset and a flag for edited forms in memory. No form values are read by this check. Video dimensions and frame counters come from the current player. The mobile sender checks local WebRTC quality statistics during active live sharing. These diagnostics are not uploaded or written to a report.

**AirMouse in Luna Mobile 2.2.** Opening AirMouse discovers Wireless debugging services over local mDNS. Pairing uses the code from your TV. This grants the phone debugging privileges, which extend beyond mouse control. The app stores its client identity in Android Keystore and remembers one TV address, a server public key fingerprint, sensitivity and floating control preference locally. Confirm the connection address on the TV the first time. A foreground service keeps the session active across apps and can retry discovery after interruptions. Disconnect with the red button in AirMouse. To revoke trust, also remove Luna-AirMouse from Wireless debugging on the TV. Use trusted networks and disable Wireless debugging after use.

AirMouse processes motion locally and transmits relative mouse movements, clicks and scrolling over ADB TLS. The optional overlay uses the display-over-other-apps permission. On request, Task Manager reads installed packages, launcher and protected service information, process names and memory from the connected TV. These results stay in memory. Confirming a stop sends the selected package name to that TV. The Web Cast shortcut requests a single-use ticket over ADB TLS from the visible, unlocked personal TV build and redeems it over the existing local HTTP connection. Any authorized ADB shell on the TV has the same access while Phone remote is enabled.

Luna Mobile 2.0 keeps regular tabs, thumbnails, history, favourites, profiles, site settings and reading progress on the phone. Its browser uses the same filter-list downloads as Luna TV. The phone does not start a remote server or check for TV APK updates. The optional voice button launches the installed speech recognizer, whose provider may process audio online. Typed suggestions use local browser data. The tab picker and two-finger send gesture exclude private tabs. System screen capture can still expose everything visible in the selected app. Stop it before switching to sensitive pages.

**Local Web Cast branch.** The Android companion processes camera frames locally for QR scanning. It remembers the last TV address. Its WebViews have their own persistent site data. Remote commands, URLs (including query strings), page position, session credentials and WebRTC signaling use unencrypted HTTP on the LAN. Only use a trusted network. The one-time QR contains a pairing ticket, not a permanent PIN. The browser remote stores its credential in local storage. The optional extension reads tab titles and URLs with permission when listing tabs. Only selected links are sent. When explicitly sharing live, the visible contents of the chosen capture surface, including sensitive content, stream over WebRTC without audio. No cloud relay is configured. See [Web Cast](docs/WEB_CAST.md).

*Luna Browser — last updated 15 November 2026*

Luna Browser ("Luna") is an open-source web browser for Android TV. **Luna does not collect, store on a server, sell or
share your personal data.** There are no accounts, no analytics, no advertising identifiers and no crash-reporting
services in the app.

## What stays on your TV

While a QR-paired mobile browser is open it polls the TV for a return page. Only TV confirmation releases the focused regular tab's address and approximate scroll percentage to the selected session. Guest and private tabs cannot be returned. An undelivered link is held in memory for at most eight seconds of eligibility, then discarded on the next check. The recipient sees the domain before accepting navigation. Links can include sensitive query strings. Use only on a trusted LAN. The mobile address bar submits search terms to Google when you enter a phrase instead of a URL.

On the laptop the optional Android installer helper serves only the companion APK over local HTTP on demand, with a random link valid for ten minutes or one completed transfer. The QR preview is only served on loopback.

History, favourites, open tabs, thumbnails, per-site settings, video positions, settings and the number of blocked ads
are stored in the app's private storage on your TV. They are never sent to the developer or to anyone else. Address
suggestions are worked out on the TV from these; what you type is not sent anywhere until you open it. Cookie banners are
only hidden: Luna never clicks *Accept* for you. *Settings → Privacy* clears history,
cookies, site data and the cache. Uninstalling Luna removes everything.

Web pages you open are rendered by the Android System WebView and may set their own cookies, as in any browser. Those
pages and their owners have their own privacy policies; Luna does not control them.

## Network requests Luna makes by itself

Besides the pages you open, Luna makes these requests. None of them carries an account, a device identifier or your
browsing history.

| Request | When | Why | Can be turned off |
|---|---|---|---|
| Filter lists from `easylist.to`, `raw.githubusercontent.com` (ABPVN and Luna's own list) and `abpvn.com` | First run, then daily | Ad and tracker blocking rules | Yes, per list (Settings → Ad blocking) |
| `api.github.com` (latest Luna release) | Once a day, **only for builds not installed from an app store** | To tell you a newer version exists | Yes (Settings → About → Check for updates) |
| Thumbnails from `i.ytimg.com` or the page's own preview image | History and Home cards | Artwork for pages you visited | Clear history to remove |

These servers see your TV's IP address, as any website does. Their own policies apply
(GitHub: <https://docs.github.com/en/site-policy/privacy-policies>).

## Profiles

Luna can keep separate history, favourites, open tabs and (on a recent web engine) sign-ins for up to five people and a
guest. This is only a separation on the TV, not an account: profile names and avatars are stored on the device and never sent
anywhere. Deleting a profile erases its data; a guest session erases itself when it ends.

## Private tabs

A private tab writes nothing about what it shows: no history entry, no *continue watching* card, no saved video position, no
thumbnail, no site icon, and it is never saved with the open tabs. On a recent web engine it has its own cookies and site
data, erased when the last private tab closes and again at every start of the app; on an older engine those are shared with
normal tabs (Luna says so when you open one). Favourites you save yourself are kept, as with any tab. Private tabs do not
hide anything from the sites you visit, your network or the TV's own system.

## Profile PINs

A profile PIN is stored on the TV only as a salted SHA-256 hash and never sent anywhere. It keeps family members out of each
other's profiles; it does not encrypt the data. Reading aloud uses the TV's own speech engine; Luna sends no text anywhere
for it.

## Phone remote

If *Settings → Phone remote* is on (it is by default), Luna listens on your home network, only while it is on screen, so a
phone on the same Wi-Fi can send addresses, searches, text and remote keys. Every request needs the 6-digit PIN shown on
the TV, nothing is sent to the internet, and nothing from the phone is stored by the developer. Turn it off in the same
settings page on networks you do not trust.

## Permissions

* `INTERNET`: to load web pages and the requests above.
* `ACCESS_NETWORK_STATE`: to show an offline message instead of a blank page.
* Microphone: Luna does not request it itself. *Voice search* uses the TV's own speech recogniser, if there is one.

## Children

Luna is a general-purpose web browser and is not directed at children. It shows whatever web content you open.

## Changes and contact

Changes to this policy are published in this file and noted in the [changelog](CHANGELOG.md). Questions: open an issue at
<https://github.com/newhalo/luna-browser/issues> or see [SECURITY.md](SECURITY.md) for vulnerabilities.
