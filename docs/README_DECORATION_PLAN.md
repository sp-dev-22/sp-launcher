# README Decoration Plan — v1.35.0

Proposed README changes for the sp-launcher repo. **Do not apply yet:**
the screenshot files below are still needed from the user, and the
catalogue (img_51..img_100) is not in the code yet. Apply after v1.35.0
is built, with the new screenshots in `docs/screenshots/`.

## 1. Hero section (top of README.md, above Screenshots)

Add badges + one hero line right under the `# SP Launcher` title:

```markdown
[![Release](https://img.shields.io/github/v/release/sp-dev-22/sp-launcher)](https://github.com/sp-dev-22/sp-launcher/releases)
[![APK Build](https://github.com/sp-dev-22/sp-launcher/actions/workflows/build-apk.yml/badge.svg)](https://github.com/sp-dev-22/sp-launcher/actions/workflows/build-apk.yml)
[![Android](https://img.shields.io/badge/Android-7.0%2B-green)](https://github.com/sp-dev-22/sp-launcher/releases)
[![License: PolyForm Noncommercial 1.0.0](https://img.shields.io/badge/License-PolyForm%20Noncommercial%201.0.0-blue)](LICENSE)

**100 Full HD wallpapers, study tools, and a launcher that stays light on low-RAM phones — free, no ads, no account.**
```

## 2. Screenshot table (replace the current Screenshots section)

Add a Wallpapers row (new screenshot) and a Home-with-wallpaper shot.
Keep the existing 5 screenshots — all 5 are still current (verified
against the code: Home, Drawer, Study Manager, Settings and Backup &
Restore screens have not changed shape since they were taken).

```markdown
## Screenshots

| Home | Home with wallpaper |
| --- | --- |
| ![Home screen with clock, study status and goals](docs/screenshots/home.jpg) | ![Home screen with a downloaded wallpaper applied](docs/screenshots/home-wallpaper.jpg) |

| Wallpapers | App Drawer |
| --- | --- |
| ![Wallpapers download list with thumbnails](docs/screenshots/wallpapers.jpg) | ![App drawer with search](docs/screenshots/app-drawer.jpg) |

| Study Manager | Settings |
| --- | --- |
| ![Study Manager progress tree](docs/screenshots/study-manager.jpg) | ![Settings screen](docs/screenshots/settings.jpg) |

| Backup & Restore |
| --- |
| ![Backup and restore screen](docs/screenshots/backup-restore.jpg) |
```

### Screenshots the user must send (new)

| File (exact name) | What to capture | How |
| --- | --- | --- |
| `wallpapers.jpg` | Settings > Wallpapers — the "Website se download karein" list, showing thumbnails, a few Downloaded tiles and at least one Download button | Scroll the download list so thumbnails are visible; portrait |
| `home-wallpaper.jpg` | Home screen with a downloaded wallpaper applied (e.g. SP Ai Agent or a nature one), clock and favorites visible over it | Apply a wallpaper first, then screenshot Home |
| `website-gallery.jpg` (optional) | The website gallery page (sp-dev-22.github.io/wallpapers) open in a browser, page 1 | Only if you want the website shown on the repo too |

### Existing screenshots — status

| File | Status |
| --- | --- |
| `home.jpg` | Still fine — Home layout unchanged |
| `app-drawer.jpg` | Still fine |
| `study-manager.jpg` | Still fine |
| `settings.jpg` | Still fine (shows Wallpapers row; new Wallpapers screen has its own shot now) |
| `backup-restore.jpg` | Still fine |

## 3. Features — wallpaper bullet (replace the stale CSS Wallpapers bullet)

Delete the **CSS Wallpapers** bullet (CSS wallpapers were removed in
v1.34.1) and the duplicated **Themes** bullet (the file lists Themes
twice — keep the "eight themes, each a full colour system" one), and add:

```markdown
- **Image Wallpapers** — 100 Full HD wallpapers (Settings > Wallpapers):
  nature, tech & AI, daily life, beauty & festivals, friendship and Hindi
  motivation quotes. Download any of them from the launcher's own gallery
  (sp-dev-22.github.io/wallpapers) — full quality, with thumbnails in the
  download list. Your own photo from the gallery works too, no new
  permission. Wallpapers show in light and dark mode, and Auto Change
  Wallpaper (Settings > Automatics) rotates your downloads every hour or
  every day.
```

Also fix in Features:

- **Favorites bar** — says "five slots in total" / "five slots can hold
  twenty apps". Wrong since v1.26.0: it is **10 slots (2 rows × 5)** and
  up to **40 apps** (10 groups × 4). Correct both numbers.
- **Widgets** — "exactly eight Home widgets" is right (Date, Time, Date
  Opens, Study Manager, Alerts, Checklist, Goals, Progress), and Date/Time
  now have their own Settings > Clock & Date section — no change needed
  here beyond keeping the count.

## 4. Privacy line (top of README, fix — currently wrong)

Current text: *"no internet at all (v1.33.0: the AI chat … is gone, so the
app makes no network request ever)"*. That was true in v1.33.0 but is
wrong since v1.34.1: wallpaper downloads and thumbnails use the internet.
Replace with:

```markdown
**Private by design.** SP Launcher has no analytics, no ads and no
account. The only thing that ever uses the internet is wallpapers —
downloading a wallpaper (or its thumbnail) from the launcher's own
gallery at sp-dev-22.github.io/wallpapers. Everything else (study,
goals, alerts, backup) is fully offline; nothing else ever leaves
your phone.
```

Same fix in the **Notes** section at the bottom: *"The AI chat is the
only feature that uses the network"* — the AI chat is gone; replace with
the wallpaper-downloads line above.

## 5. What's New sections (add at the top of the version history)

Add, above "What's new in 1.34.0", in the same style as the existing
sections — copy the English text from
`docs/WHATS_NEW_1_35_0_EN.md` and `docs/WHATS_NEW_1_34_3_EN.md`:

- **What's new in 1.35.0** — 100 wallpapers, website + launcher in sync, thumbnails for all 100, 14 Hindi quote wallpapers (10 new).
- **What's new in 1.34.3** — 50 wallpapers, 24 new, thumbnails for all 50, clear Devanagari quotes.
- **What's new in 1.34.2** — bundled wallpapers removed, website-only, lighter app (one-line summary in `docs/WHATS_NEW_1_34_3_EN.md`).
- **What's new in 1.34.1** — CSS wallpapers removed, website gallery + downloads, auto-change (one-line summary in the same file).

Also correct the **What's new in 1.34.0** section: it says the 16
wallpapers are "pre-set" and bundled ("APK me +1.7 MB", "image chunoge
to CSS hat jayega") — true at 1.34.0, but the pre-sets were removed in
v1.34.2. Add one line at the end of that section: *(v1.34.2: the bundled
pre-sets are gone — the same wallpapers now live only on the website.)*

## 6. Other release pages (optional, same pattern)

The same 3–4 bullet English text from `docs/WHATS_NEW_1_35_0_EN.md`
(v1.35.0) and `docs/WHATS_NEW_1_34_3_EN.md` (v1.34.3 + the v1.34.2 /
v1.34.1 / v1.34.0 one-liners) can be pasted as the release notes on the
matching GitHub release pages. No other release pages need changes —
v1.33.0 and older notes are historical and still accurate for their
versions.
