# SP Launcher

[![Release](https://img.shields.io/github/v/release/sp-dev-22/sp-launcher)](https://github.com/sp-dev-22/sp-launcher/releases)
[![APK Build](https://github.com/sp-dev-22/sp-launcher/actions/workflows/build-apk.yml/badge.svg)](https://github.com/sp-dev-22/sp-launcher/actions/workflows/build-apk.yml)
[![Android](https://img.shields.io/badge/Android-7.0%2B-green)](https://github.com/sp-dev-22/sp-launcher/releases)
[![License: PolyForm Noncommercial 1.0.0](https://img.shields.io/badge/License-PolyForm%20Noncommercial%201.0.0-blue)](LICENSE)

**A lightweight, student-focused Android launcher that stays smooth on low-RAM phones — free, no ads, no account.**

SP Launcher replaces your home screen with a simple three-page layout — Settings on the
left, Home in the center, App Drawer on the right — and keeps study close at hand: a study
planner, goals tracker, flashcard reminders and exam countdowns, all built with Kotlin
and Jetpack Compose and designed to run well on Android Go and other low-RAM phones.

**Private by design.** No analytics, no ads, no account. The internet is used only to
download wallpapers from the launcher's own gallery
([sp-dev-22.github.io/wallpapers](https://sp-dev-22.github.io/wallpapers)) and for an
optional once-a-day check for a new version on GitHub (no user data is sent; it can be
turned off in Settings). Everything else — study, goals, alerts, backup — is fully
offline and never leaves your phone.

## Screenshots

| Home | App Drawer |
| --- | --- |
| ![Home screen with clock, study status and goals](docs/screenshots/home.jpg) | ![App drawer with search](docs/screenshots/app-drawer.jpg) |

| Settings | Apps |
| --- | --- |
| ![Settings screen](docs/screenshots/settings.jpg) | ![Settings Apps tab with Focus, Recharge, Expense and QR Scanner](docs/screenshots/apps.jpg) |

| Wallpapers | Downloaded wallpapers |
| --- | --- |
| ![Wallpapers screen with gallery picker and downloaded tiles](docs/screenshots/wallpapers.jpg) | ![Downloaded wallpapers grid](docs/screenshots/wallpapers-downloaded.jpg) |

| Download list | What's New |
| --- | --- |
| ![Website download list with thumbnails](docs/screenshots/wallpapers-download.jpg) | ![What's New popup](docs/screenshots/whats-new.jpg) |

| Automatics | Themes |
| --- | --- |
| ![Automatics screen with auto night mode and wallpaper change](docs/screenshots/automatics.jpg) | ![Themes sheet with wallpaper colours and Night Mode](docs/screenshots/themes.jpg) |

| QR Scanner | Search |
| --- | --- |
| ![QR Scanner screen](docs/screenshots/qr-scanner.jpg) | ![Search screen with Search Settings menu](docs/screenshots/search.jpg) |

| Study Manager | Backup & Restore |
| --- | --- |
| ![Study Manager progress tree](docs/screenshots/study-manager.jpg) | ![Backup and restore screen](docs/screenshots/backup-restore.jpg) |

| Website Gallery (300 photographic wallpapers) |
| --- |
| ![Website wallpaper gallery](docs/screenshots/website-gallery.jpg) |

## Features

- **Three-page layout** — Settings, Home and App Drawer, with a Favorites bar (10 slots,
  app groups of up to 4 apps each — 40 apps in reach), real app icons and notification
  badges.
- **10 built-in apps** — Study Manager, Study Popups (flashcards with spaced repetition),
  Goals, Alerts with target-date countdowns, Checklist, Progress, Focus timer, Mobile
  Recharge Manager, Expense Manager and QR Scanner. Each can be locked with a PIN and
  fingerprint, and each has its own Import / Export / Share in its three-dot menu
  (Settings > Apps): Export saves a JSON backup of that app, Import merges a JSON
  backup back in without overwriting anything already on the phone, and Share
  sends a PDF. Those are the only two file formats.
- **Wallpaper colours** — no fixed themes. The launcher's Dark / Lite / Lighter colour
  roles are read from your current wallpaper, so the whole launcher re-colours itself
  whenever the wallpaper changes. No wallpaper means neutral colours.
- **Wallpapers** — the 27 wallpapers of the 2027 Special in the app (v1.42.0), plus the
  377 photographic wallpapers on the
  [website gallery](https://sp-dev-22.github.io/wallpapers), plus your own gallery photos
  (single or multi-import). Downloaded wallpapers can be deleted by hand (never
  automatically). Auto Change Wallpaper rotates your downloads hourly or daily.
- **Focus clock** — a floating timer over other apps while a Focus session runs,
  in three faces: sand hourglass, digital clock or analog clock (drag it anywhere;
  double-tap spins the hourglass). Show/Hide, Close and Short/Long break controls
  live in its fixed notification. The timer is saved, so it survives the app being
  killed. Study Popups cards can also float in a small transparent overlay window
  instead of a notification, if you choose that delivery route.
- **System Widgets** — add Android system widgets (Clock, Calendar, Weather and more) to
  Home from Settings > System Widgets, alongside the launcher's own eight Home widgets.
- **QR Scanner** — scan with the camera (no CAMERA permission needed) or from a gallery
  image, offline. Smart actions for UPI, Wi-Fi, links, calls, email and locations, with
  scan history.
- **Custom Tabs** — up to 20 drawer tabs with your own names; reorder them with
  long-press > Reorder. One app sits in only one tab. The All Apps tab shows every app
  in one scrollable list grouped by category section, with section chips to jump —
  the category filling the middle of the screen stays highlighted, its chip kept
  in view.
- **SP Assistant search** — apps, contacts, files, tasks, notes and study classes in one
  search, with a built-in calculator, unit conversion and voice input.
- **App Lock & Hidden Apps** — PIN + fingerprint lock for any app, and a PIN-protected
  vault for hidden apps. The PIN is stored only as a secure hash.
- **Low Battery Mode** — separate Battery and Timer trigger toggles: auto-start on either,
  both, or neither (manual on/off too). Wallpaper off, Night Mode, animations and
  Automatics off while it runs; everything restored when it ends.
- **System Alerts** — notifications where they matter: auto-backup folder problems,
  backup saved/failed, Low Battery on/off, new updates on GitHub, wallpaper download
  failures and low storage — with a toggle and a manual "Check for updates" in Settings.
- **Backup & Restore** — everything in one ZIP file (data plus wallpapers), old backups
  restore safely, and an optional daily auto-backup into a folder you pick.
- **English UI** — the whole interface is in English, for users everywhere.

For what changed in each version, see the
[Releases page](https://github.com/sp-dev-22/sp-launcher/releases) — every version's
notes live on its own release page.

## Download

Download the latest APK from the
[latest release](https://github.com/sp-dev-22/sp-launcher/releases/latest) and install
it. Older versions stay available on the
[Releases page](https://github.com/sp-dev-22/sp-launcher/releases).

- Android 7.0 and above (`minSdk` 24)
- Built to run smoothly on low-RAM phones, including Android Go devices

## Building

```
gradle assembleDebug
```

Kotlin and Jetpack Compose. The only bundled library is the ML Kit barcode model used
for offline QR gallery scanning.

## Card file format

Study Popups cards are imported from JSON — either a plain list, or an object with a
`cards` list:

```json
{
  "deck": "RRB GK",
  "cards": [
    { "front": "Capital of India?", "back": "New Delhi" },
    { "front": "Largest planet in our solar system?",
      "options": ["Jupiter", "Saturn", "Earth", "Mars"], "correct": 1 }
  ]
}
```

`front` is required. Give `back` for the answer, or `options` + `correct` (1-based) for
an MCQ and the back is filled in as `Answer: 1) Jupiter`. `q`/`a` are accepted as aliases.

## Notes

- The network is used only for wallpaper downloads and the optional daily update check
  (see above). Everything else is fully offline.
- Reminders and card notifications use `AlarmManager.setAndAllowWhileIdle`, so no
  exact-alarm permission is needed.
- On aggressive battery-saving phones, allow the app to auto-start and set battery usage
  to "no restrictions", or background alarms may not fire.
- A launcher needs the `QUERY_ALL_PACKAGES` permission to list the apps installed on the
  phone. The list never leaves the device.
- All Files Access (`MANAGE_EXTERNAL_STORAGE`) is optional and is used only by the files
  search, only when you grant it in system settings.

## Support

SP Launcher is free and has no ads. If it saves you some time, you can send a tip on UPI —
any amount, once, no subscription.

- UPI: `sp.26@ptyes`
- Website: [sp-dev-22.github.io](https://sp-dev-22.github.io/)
- GitHub: [@sp-dev-22](https://github.com/sp-dev-22)
- YouTube: [@SPDev22](https://youtube.com/@SPDev22)
- Email: [somu.22.2026@gmail.com](mailto:somu.22.2026@gmail.com)

## License

[PolyForm Noncommercial License 1.0.0](LICENSE) — Copyright 2026 Somdatt Prajapat.

In plain words: you may read, copy, modify and use this code for **personal,
noncommercial** purposes. You may **not** use it commercially or ship it as a product,
and you may not use it at production level, without permission.

Note that this is deliberately *not* an open-source license in the OSI sense, so the app
is not eligible for F-Droid or other catalogs that require a free-software license.
