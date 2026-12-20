# Changelog

All notable changes to this project are documented here.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/) (while below 1.0, minor versions may change behaviour).

## [Unreleased]

- Luna TV Manager 4 adds an optimized personal build, a remote-friendly dashboard with TV app shortcuts, memory-aware tab suspension, four performance modes, video frame statistics and recovery after renderer loss.
- Luna Mobile 2.3 adjusts WebRTC output under sustained encoder or bandwidth pressure. Task Manager reuses one short-lived TLS connection for validation, a confirmed stop and the follow-up check.

- Luna Mobile 2.2 keeps AirMouse connected across apps, adds an optional floating pad and an on-demand TV task list, and reduces idle sensor and network activity. Personal Web Cast 3 lets the connected phone start Cast without scanning a QR code.

- Luna Mobile 2.1 adds a personal AirMouse preview on Android 10+. Pair directly with a TV over Wireless debugging, then use touch, two-finger scroll, or wrist movement. The TV needs the Android HID tool and UHID support. End-to-end testing on the Find N5 is pending.

- Luna Mobile 2.0 uses the same browser, themes, cards, tab manager, search suggestions, reading tools and filters as Luna TV. Phone controls support touch, pinch zoom, portrait and landscape split view, and two-way Web Cast. The local APK updates the 1.1 package.

- Web Cast 1.1 adds standalone mobile browsing, a two-finger downward swipe and a TV toolbar action to return one page to a QR-paired phone at the current reading position.

- Web Cast local branch: one-time QR pairing, Android sender and two-finger handoff, desktop sender and tab picker, remote groups and split view, video-only WebRTC, smaller TV controls.

## [0.10.3] - 2026-11-20

### Changed
- With *Snap pointer to links* on, a short press of an arrow now nudges the pointer a few pixels, and holding the arrow jumps from link to link (repeating while held). Before, it was the other way round, which made small targets such as a page player's seek bar hard to reach. On a seek bar, holding Left / Right slides along it.
- Holding an arrow on top of a video or a player frame (whose own controls Luna cannot see, they often live in another site's frame), or with no link nearby, now moves the pointer freely and accelerating instead of stepping.

### Added
- Number keys jump the video in the page to that tenth (0 = start, 5 = halfway), like in fullscreen, unless a text field has the focus. The play / pause and rewind / forward keys already worked in the page.
- More player sliders are recognised as targets: volume bars and the progress bars of the common player kits (Video.js, Plyr, JW Player, MediaElement, DPlayer, xgplayer).

## [0.10.2] - 2026-11-19

### Fixed
- The pointer no longer jumps over thin seek bars in a page's own video player. Seek bars are often only a few pixels tall, so they were not counted as clickable. Range inputs, `role=slider`, `<progress>` and seek / scrub / timeline bars on pages with a video are now targets with a taller hit area; up / down land on the bar at the pointer's own position, and left / right slide along it instead of jumping to the next button.

## [0.10.1] - 2026-11-18

### Changed
- The name under the icon in the TV launcher follows the TV's language: *Trình duyệt Luna*, *Navegador Luna*, *Navigateur Luna*, *Браузер Luna*, *Luna ブラウザ*, *Luna 브라우저*, *Luna 浏览器* (English and German keep *Luna Browser*). The store listing name is unchanged.
- Address suggestions are ranked faster (accents are folded once per entry, not at every key press).

### Security
- The video bridge that lets the remote drive a player inside another site's iframe accepted commands from any frame: an ad frame could pause, seek or change the speed of the video. A frame now obeys only its own parent (Luna's relay from the top page), and the top page only Luna.
- Blocked ads in private tabs and in the guest profile are no longer added to the saved total (the guest leaves nothing behind).

### Fixed
- Cookie banners could stay visible when the hiding script ran before the page had a document; it now waits for the page end run.

## [0.10.0] - 2026-11-18

### Added
- **New fullscreen video controls**: the title on top, the times and seek bar, and a row of buttons (Down): −10 s, play / pause, +10 s, **skip 30 s**, **speed** (0.5× to 2×, kept for the next video of the tab) and exit. **Number keys** jump like on YouTube (5 = halfway, 0 = start); CH+ / CH− skip 30 s.
- **Split screen** (toolbar *Split*): two tabs side by side. The framed half gets the keys; switch with the blue key, the toolbar, or by pushing the pointer across the middle. Both halves stay live.
- **Find on page** (toolbar *Find*): type a word, Up / Down step through the matches, Back closes.
- **Suggestions while typing** an address or a search, ranked on the TV from open tabs, favourites and history (accents ignored). Nothing typed is sent anywhere.
- **Dark pages** (off by default; Settings → Browsing, or per site in the Site panel), using the web engine's own darkening.
- **Cookie banners hidden** without accepting anything (on by default; Settings → Ad blocking).
- The toolbar shows **how much was blocked on the page**; Settings shows the total since install.

### Changed
- The address box moved out of `HomeScreen` into `ui/home/InputDialogs.kt` (with the find box).
- The error screen's buttons wrap when the page is half the screen wide.

## [0.9.3] - 2026-11-17

### Changed
- Pointer snapping only jumps to links **near the pointer**: the next item along the arrow (measured edge to edge from the item under the pointer), preferring the same row or column, within about 40 % of the screen that way. When nothing is near, the pointer moves a step (or the row slides sideways) instead of flying to a far corner of the page. Modelled on link browsing in TV browsers and the CSS spatial navigation draft.
- With snapping on, a press with no link nearby moves the pointer a step instead of scrolling the page; the page scrolls only when the pointer is near the top or bottom edge.
- Fine adjustments are easier: holding an arrow starts slowly (then accelerates as before), and a small nudge is no longer pulled onto a nearby link when you let go.

### Fixed
- On pages shown zoomed out or in (Wikipedia, most desktop-width sites), snapping placed the pointer up to ~15 % off the link it meant, often on plain text next to it: link positions ignored the page's zoom (`visualViewport.scale`). They now include it.

## [0.9.2] - 2026-11-17

### Fixed
- Pointer snapping did nothing on sites that overwrite `window.innerWidth` (vn2d does): the arrows scrolled blindly and the pointer drifted. Luna now measures the page with `clientWidth`/`clientHeight`; the pop-up guard got the same fix.
- Episode lists that scroll sideways (episodes 16 and up hidden to the right): pressing Right at the end of the row now scrolls the row, so every episode can be reached.

## [0.9.1] - 2026-11-17

### Added
- **Pointer snaps to links**: a short press of an arrow jumps the pointer to the nearest clickable item in that direction; holding still moves it freely and settles on a nearby link when released. Turn off in Settings.

### Fixed
- Pressing OK on a link far down a long page could do nothing and jump the page back up (episode numbers on video sites). The pointer click now lands where the pointer is.

## [0.9.0] - 2026-11-16

### Added
- **Private tabs** (*Ẩn danh* / *Private* next to the search bar on Home, and *New private tab* in the tab switcher): no history, no *continue watching* entry, no saved video position, no thumbnail or site icon, never restored after a restart. A private tab has its own cookies and site data (where the web engine supports profiles), erased when the last private tab closes and at every start. A small badge marks private pages; Home hides *continue watching* and history suggestions while one is open.

### Fixed
- Sites that answer only on `www.` (for example `vn2c.my`, the old address of a film site) no longer end in "Page not responding": when a page cannot be reached Luna also tries `www.`; for a site typed without `https://` it then tries plain `http://`, and text that is not a site at all is searched for. An explicit `https://` address is never downgraded.
- `3.14` or `v1.2.3` typed in the address box are searched for instead of being opened as websites.

### Added
- A certificate error offers **Open anyway (not secure)** for that site until Luna is closed (a wrong date on the TV or a small site's expired certificate used to leave no way in).

## [0.8.0] - 2026-11-15

### Added
- **Sakura**, a pink theme with slowly tumbling petals.
- **Glass look** (*Settings → General*): translucent buttons, cards and rows with a light edge and a soft sheen. Plain paint, no blur, so it costs weak TVs next to nothing. Off by default.

### Changed
- Background particles (embers, fireflies, stars, petals) are stamped at full resolution from small soft sprites, so they are round instead of blocky. Lights and waves are unchanged.

## [0.7.1] - 2026-11-15

### Added
- **Themes**: *Luna* (default), *Dusk*, *Forest*, *Ocean*, *Night sky* and *Graphite*, chosen in *Settings → General → Theme*. Each has its own colours (background, surfaces, accent) and background motion: drifting lights, rising embers, fireflies, waves, twinkling stars, or nothing at all (Graphite, pure black). Reduce motion and *Animated background* still freeze them. Measured on the MiTV: idle GPU time per frame is the same as the original background in every theme (12.9 ms), and Graphite draws nothing while idle.

### Fixed
- Phone remote: the remote tab now fits the phone screen without scrolling (pad and buttons scale with the screen height); the Type and Favorites tabs scroll inside their own area while the tab bar stays at the bottom.
- Remote navigation: Right on the last card of a Home row no longer jumps into the row below, and Left from a Settings item always returns to the category being shown (it used to land a few categories further down).

## [0.7.0] - 2026-11-15

### Added
- **Profile PINs**: a profile can ask for a 4-digit PIN (number keys on the remote or an on-screen pad, entered twice when set). A profile with a PIN opens behind the *Who's watching?* picker at start-up; opening, editing or deleting it needs the PIN, Back at the picker leaves Luna, and the phone remote can't open pages while it is shown. Only a salted SHA-256 is stored; five wrong tries start growing waits (30 s up to 5 min). It keeps family members apart; it is not encryption.
- **Live tab thumbnails**: opening the tab switcher from a page first takes a fresh screenshot of it (never more than half a second), so each tab card shows what the page looks like now. Thumbnails are removed with the tab, the history and when the profile changes.
- **Reading mode text size**: Left / Right while reading make the text smaller or larger (5 steps, 89 % to 158 %); the choice is remembered and also in *Settings → Browsing*.
- **Read aloud**: OK in reading mode starts the article with the TV's speech engine (in the article's language when the engine has it), highlights the paragraph being read and scrolls to it; OK or Play/Pause pauses and resumes from that paragraph. Long paragraphs are cut at sentence ends for the engine.

## [0.6.0] - 2026-11-15

### Added
- **Web engine check**: *Settings → About* grades the TV's system WebView (up to date / outdated / too old) with how to update it; Home shows a line when it is outdated. (Chromium 110+ is "up to date".)
- **Reading mode**: a *Read* button on the toolbar rebuilds the page's article as a clean dark reading page (large type, reading time, headings, lists, quotes, pictures). Up / Down scroll, Back returns to the page. The reading page is built from escaped text in a separate document: nothing from the page runs in it.
- **Favourites from the phone**: a third *Saved* tab on the phone page lists the TV's favourites (tap to open, trash with a second tap to remove), and *Save to favorites* appears next to a shared link and in the Type tab. Up to 60 favourites.
- **Profiles**: up to five profiles and a guest. Each has its own history, favourites, continue-watching positions and open tabs; with a recent WebView also its own cookies and sign-ins. *Who's watching?* picker (optional at start-up), manage screen (name, colour, delete), a round profile button and greeting on Home. Guest mode keeps nothing and erases its web data when it ends. Existing data becomes the *Main* profile.

### Added
- `AGENTS.md` (project brief for AI coding assistants) and a `CLAUDE.md` that imports it.

## [0.5.1] - 2026-11-15

### Fixed
- Phone page: a link and the pairing PIN in the same address fragment no longer lose the PIN (found by the new jsdom test in `tools/phonepage-test`).

### Changed
- **No third-party icon service**: Home cards for built-in sites show a lettered tile in the site's colours until the site has been opened once; its own icon is then saved on the device. The app no longer contacts `google.com/s2/favicons`.
- Logo, banner and store graphics re-set in Roboto (open licence); notices for the screenshot artwork added; documentation wording about video sites made neutral.

## [0.5.0] - 2026-11-15

### Added
- **Update notice**: for builds installed outside a store, Luna checks GitHub once a day and shows "Luna X is available" on Home, with a QR code to the download page in Settings → About. It never installs anything itself and can be switched off. Store installs skip it.
- **Store-ready**: a launcher banner that shows the name, `PRIVACY.md`, `store/` (listing text in 10 languages and Play graphics), an `.aab` built by the Release workflow, and no dependency-info block in the APK. See docs/PUBLISHING.md.
- **Report a problem** (Site panel): a QR code opens a GitHub report pre-filled with the page address (without query or fragment), Luna and WebView versions and the filter-list date. The TV sends nothing itself.
- **Share from the phone**: a bookmarklet on the phone page brings a page address from the phone browser to the TV, opened after one confirming tap.

## [0.4.1] - 2026-11-15

### Added
- **History as a grid**: a button switches the History page between the list and a grid of 16:9 cards (remembered).
- **Thumbnail size** (Settings → Home): large, medium or small tiles on Home and in the History grid, so more fit on screen.

### Fixed
- Tab switcher: the row of cards no longer stays scrolled after a tab is closed.
- Settings: the title no longer scrolls out of view; the category list fits without scrolling.

## [0.4.0] - 2026-11-15

### Added
- **Tabs**: up to 8 pages open at once. Each tab has its own WebView, but only 3 (2 on low-memory TVs) are live at a
  time; the others are frozen to an address and loaded again when selected, so a TV's memory is never exhausted.
  A *Tabs* screen (toolbar button, or on Home once something is open) shows them as the same 16:9 cards as Home:
  OK opens one, Down reaches *Close tab* / *Close other tabs* / *New tab*. Tabs come back after a restart.
- **Site settings**: a *Site* panel in the toolbar changes desktop site, text size, ad blocking and control mode for
  just the site you are on (every field falls back to the global setting). *Settings → Browsing* shows how many sites
  have overrides and can reset them. Useful when one site breaks with the blocker on, or needs bigger text.
- **Filter rules without a release**: Luna's own `luna.txt` is also downloaded daily from this repository; the copy
  with the higher `! Version:` wins. `BundledListTest` guards the file in CI.
- **Phone touchpad**: a *D-pad / Touchpad* switch in the phone's Remote tab. Drag to move the pointer (with
  acceleration), tap to click, two fingers to scroll; where there is no pointer (menus, Home, video) swipes become
  D-pad presses. The phone connection is now kept alive for a smooth pointer.
- Video position is also remembered for videos that play inside the page (not only fullscreen).
- Debug builds install next to the release app (`com.luna.browser.debug`, "Luna (debug)").

### Changed
- The browser toolbar has two rows (address on top, actions below) to make room for *Tabs* and *Site*.
- Toolchain: Android Gradle Plugin 8.13, Gradle 8.14, Kotlin 2.1 (with the Compose compiler plugin), Compose BOM
  2024.12, compileSdk 36 and newer AndroidX / Coil libraries.

## [0.3.1] — 2026-11-15

### Added
- **Remote pad on the phone page**: a *Remote* tab with D-pad (hold to repeat, so the pointer glides), OK, Back, Home,
  Menu, rewind / play-pause / fast-forward and volume; the typing tools moved to a *Type* tab.

### Changed
- The phone page was redesigned for thumbs: a round D-pad with a large OK, rounded icon buttons (inline SVG instead of
  text glyphs), a volume pill, bottom tabs, toast messages, haptic feedback, safe-area and small-screen layouts.
- Wrong-PIN lock-out is counted per phone (with a much higher shared ceiling), and the request queue is longer, so
  several phones can be used together.

### Fixed
- Home: *Up* from a row goes to the row above instead of jumping to the search bar; history merges the `m.` / `www.` /
  `#fragment` variants of one page into a single entry.
- Home: moving down to the *Your sites* (or *Favourites*) row no longer slides its first card to the screen edge,
  cuts the row off at the bottom or leaves the previous row peeking under the search bar. Compose's automatic
  "scroll the focused card into view" competed with the row-snap animation; rows now keep a 48 dp margin at both ends.

## [0.3.0] — 2026-11-14

### Added
- **Continue where you left off**: videos of three minutes or more remember their position (checked twice a second
  while fullscreen, saved every few seconds). Reopening the page seeks back and says so; Home cards show a progress
  bar. Videos that are almost finished are forgotten; a different video on the same page (an ad, a changed
  episode) is never seeked.
- **Phone remote**: a small LAN web server (only while Luna is on screen) lets a phone send an address, a search or
  text for the focused page field. PIN-paired, rate-limited, web pages only. *Settings → Phone remote* shows a QR
  code (scan it to open the page already paired), the address and the PIN, and can issue a new PIN. `ResumeRulesTest`, `PhoneRemoteTest`.
- **Localisation**: all UI text moved to string resources. Ten languages — English (default), Vietnamese,
  Spanish, French, German, Portuguese, Russian, Japanese, Korean, Simplified Chinese. The UI follows the TV's
  system language; *Settings → General → Language* overrides it live. Android 13+ per-app language picker supported.
- Regional defaults: quick-access sites, search engines, voice-search language and filter lists per language.
- **Works across TVs**: the UI is laid out on a 960 dp canvas derived from the screen's pixels (720p–4K and any
  density setting look the same), a low-memory profile for entry-level TVs, Info / Bookmark open the toolbar and the red
  key toggles pointer / link mode for remotes without a Menu key, fallback for older WebViews. See
  [docs/COMPATIBILITY.md](docs/COMPATIBILITY.md).
- **EasyList** as a filter list (on by default except for Vietnamese, where ABPVN is).
- `LocalizationTest` (same keys, placeholders and plural forms in every language), `docs/LOCALIZATION.md`.

### Changed
- Documentation, scripts and repository files are now in English.
- Signing: debug builds use the public `app/dev.keystore`; release builds read a private key from environment
  variables (`LUNA_KEYSTORE_FILE`, …) and fall back to the dev key.

### Repository
- Gradle wrapper, release workflow, Dependabot (monthly, grouped), issue / PR templates, contribution and
  security policies, code of conduct, third-party notices.

## [0.2.0] — 2026-11-14

### Added
- **Streaming-style home screen**: animated aurora background, full-screen backdrop that follows the focused
  card, 16:9 cards with real thumbnails (video thumbnails, `og:image`, page screenshots), "continue watching",
  your sites, favourites, clock and voice search.
- **Standard ad-blocking engine** (Adblock Plus / uBlock Origin syntax) with the community **ABPVN** lists,
  refreshed daily, plus Luna's own bundled list. Per-list toggles and rule counts in Settings.
- **Pop-up guard**: blocks cross-site pop-ups and unsolicited redirects, removes invisible click-catching
  overlays and "please disable your ad blocker" dialogs.
- **Cross-iframe video control**: play / pause / seek with the remote even when the player lives in an iframe
  on another domain.
- **Debounced, accelerating seek**: key repeats accumulate into one seek with a preview of the target time.
- History and Favourites screens with thumbnails; first-run tip; error panels for offline, DNS, timeout and TLS.
- Unit tests for the filter engine; on-TV tools for ad-blocking checks (`tools/sitecheck`) and frame timing
  (`tools/perf`).

### Changed
- Start-up 4.5 s → 0.6 s and ~9 → ~55 fps on the home screen (release build, baseline profiles, far fewer
  full-screen GPU layers). See [docs/PERFORMANCE.md](docs/PERFORMANCE.md).
- Clicks are delivered as touch taps (Chromium ignores synthetic mouse-button events).

## [0.1.0] — 2026-11-14

### Added
- First version: Jetpack Compose TV UI on the system WebView, virtual cursor, floating toolbar, fullscreen
  video controls, host-based ad blocking, settings, history and favourites.

[Unreleased]: https://github.com/newhalo/luna-browser/compare/v0.7.0...HEAD
[0.7.0]: https://github.com/newhalo/luna-browser/compare/v0.6.0...v0.7.0
[0.6.0]: https://github.com/newhalo/luna-browser/compare/v0.5.1...v0.6.0
[0.5.1]: https://github.com/newhalo/luna-browser/compare/v0.5.0...v0.5.1
[0.5.0]: https://github.com/newhalo/luna-browser/compare/v0.4.1...v0.5.0
[0.4.1]: https://github.com/newhalo/luna-browser/compare/v0.4.0...v0.4.1
[0.4.0]: https://github.com/newhalo/luna-browser/compare/v0.3.1...v0.4.0
[0.3.1]: https://github.com/newhalo/luna-browser/compare/v0.3.0...v0.3.1
[0.3.0]: https://github.com/newhalo/luna-browser/releases/tag/v0.3.0
