# Design system

Luna is designed **TV-first, remote-first, dark**, in the spirit of streaming apps — content (especially video)
first, chrome second. The layout is drawn on a **960 × 540 dp** canvas. Most Android TVs report exactly this
(720p, 1080p and 4K panels alike), and the app enforces it: the density is derived from the screen's pixels
(`ui/theme/Scale.kt`), so the UI keeps the same physical size on any TV, whatever density setting its maker chose.

## Principles

1. **Everything works with a D-pad.** No touch-only control, no focus trap; Back always leaves the current layer.
2. **Focus is unmistakable.** Scale, elevation, a bright ring and a lighter fill together — never colour alone.
3. **Readable from ~3 m.** Large type, generous spacing, nothing important in the outer 5 % (overscan).
4. **Calm motion, cheap on the GPU.** Short fades and slides (100–250 ms); no blur; never more than a couple of
   full-screen layers (see [PERFORMANCE.md](PERFORMANCE.md)).
5. **Show, don't list.** Thumbnails and artwork over text rows wherever we have them.

## Tokens (`ui/theme/Theme.kt`)

| Token | Value | Use |
|---|---|---|
| `Bg` | `#0B0D12` | App background |
| `Surface` / `SurfaceHigh` / `SurfaceFocus` | `#151922` / `#1F2530` / `#2E3748` | Cards, search bar, focused fill |
| `Glass` | `#2EFFFFFF` | Controls on top of artwork |
| `Accent` | `#8AA4FF` | Brand, progress, selection |
| `TextPrimary` / `TextSecondary` | `#F3F5F9` / `#A9B1C1` | Text (contrast ≥ 7:1 / 8:1 on `Bg`) |
| `Danger` / `Success` | `#FF8A8A` / `#6EE7A8` | Always paired with text or a ✓ mark |
| Safe area | 48 dp horizontal, 27 dp vertical | ≈ 5 % overscan margin |

Type scale (sp): display 40 · title 26 · body 18 · label 16 · caption 15. The two 56 dp toolbar rows use 22 dp icons, an 8 dp gap and 10 dp outer padding. The WebView zoom and 960 × 540 layout are unchanged.

## Focus

Every interactive element is a `FocusSurface` (`ui/components/Tv.kt`): scale 1.06 in 160 ms, elevation shadow,
a 3 dp white ring and a lighter fill. Scroll containers keep inner padding so a scaled item is never clipped. On Home the rows are not scroll containers at all: the focused row is slid to the top with a translation and a focused card is revealed keeping a 48 dp margin at both ends, because the framework's automatic scroll-into-view fought those animations (see `ui/home/HomeScreen.kt`).
`rememberFocus` restores the last focused item when you come back to a screen.

## Motion

Fades, slides and scales of 100–250 ms. **Settings → General → Reduce motion** sets every duration to 0 and
freezes the animated background.

## Themes

Seven palettes (`ui/theme/Themes.kt`): Luna, Dusk, Forest, Ocean, Night sky, Sakura, Graphite. Colour tokens (`Bg`, `Surface*`, `Accent*`,
`Scrim`) are getters over the active palette; text, danger and success colours are the same in every theme. Rules for a new
theme: a dark background (luminance under 0.03), accent contrast of at least 7:1 on the background and 4.5:1 on the focused
surface, surfaces getting lighter step by step (`ThemesTest` checks all of it), and a motion that is painted into the
160×90 backdrop bitmap in `Aurora` — never as extra GPU layers. Particles (embers, fireflies, stars, petals) are the one
exception: they are stamped at full resolution from small tinted sprites (a blocky dot is what a 160×90 bitmap gives), so keep
their count small (a few dozen). Add the name to `strings.xml` in all ten languages.

### Glass look

Optional (`K.GLASS`, `LocalGlass`): `FocusSurface` swaps its opaque fill for a translucent diagonal sheen, a light rim that is
brightest on top, and no shadow. The focus ring stays solid white. It is only paint — no blur and no offscreen layer, which
this TV class cannot afford. Real backdrop blur is deliberately not used.

## Components

`FocusSurface`, `TvButton`, `IconLabelButton` (icon + text label — never a bare icon), `MediaCard` (16:9,
artwork or brand gradient), `SiteIcon`, `EmptyState`, `ToastHost`, `Aurora`, `Backdrop`, `LightCrossfade`
(`ui/components/`).

## Remote map

| Key | Page (cursor mode) | Fullscreen video |
|---|---|---|
| D-pad | Short press: nudge the pointer 8 dp; hold (after 0.22 s): jump to the next nearby link or button in that direction, same row / column first, only within a zone around the pointer (`SnapRules`; setting *Snap pointer to links*), else scroll, repeating every 0.4 s while held; with snapping off, or on a video / player frame, or with nothing near, hold moves freely (accelerates); number keys jump the page's video (0–90 %); push at the top/bottom edge to scroll; Up at the very top opens the toolbar | Left / Right seek (hold to accelerate); Down selects the button row (−10 s, play, +10 s, skip 30 s, speed, exit: Left / Right move, OK presses, Up returns); 0–9 jump to 0–90 %; CH+ / CH− skip 30 s |
| OK | Click | First press shows controls, then play / pause |
| Hold OK | Switch cursor ⇄ link-focus mode | — |
| Menu / Info / Bookmark | Toggle the floating toolbar | Toggle toolbar |
| Red colour key | Switch pointer ⇄ link mode | — |
| Blue colour key | Split screen: the other half gets the keys (also: push the pointer across the middle) | — |
| Up / Down while finding | Previous / next match (toolbar *Find*) | — |
| Back | Close toolbar → page history → Home → exit | Hide controls → leave fullscreen |
| Hold Back | Open the toolbar | Leave fullscreen and open the toolbar |
| Play/Pause, FF, RW | Control the page's video | Same |
| CH+/CH− or Page Up/Down | Scroll a page | — |

Home, volume and power keys are never intercepted.

## States

Page loading bar · offline / DNS / timeout / TLS error panels (Try again · Change address · Home) · video
buffering and playback-failed overlays · empty History / Favourites · filter-list update failure.

## Screenshots

See the [screenshots gallery](SCREENSHOTS.md). Source images live in `docs/screenshots/`.
