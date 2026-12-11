# SP Launcher

[![Release](https://img.shields.io/github/v/release/sp-dev-22/sp-launcher)](https://github.com/sp-dev-22/sp-launcher/releases)
[![APK Build](https://github.com/sp-dev-22/sp-launcher/actions/workflows/build-apk.yml/badge.svg)](https://github.com/sp-dev-22/sp-launcher/actions/workflows/build-apk.yml)
[![Android](https://img.shields.io/badge/Android-7.0%2B-green)](https://github.com/sp-dev-22/sp-launcher/releases)
[![License: PolyForm Noncommercial 1.0.0](https://img.shields.io/badge/License-PolyForm%20Noncommercial%201.0.0-blue)](LICENSE)

**50 hand-picked Full HD wallpapers (200 on the website), study tools, and a launcher that stays light on low-RAM phones — free, no ads, no account.**

A lightweight, student-focused Android launcher built with Kotlin and Jetpack Compose.

SP Launcher replaces your home screen with a simple three-page layout — Settings on the
left, Home in the center, App Drawer on the right — and keeps study close at hand: a study
planner, goals tracker, flashcard reminders and exam countdowns, all designed to stay
smooth on low-RAM phones.

**Private by design.** SP Launcher has no analytics, no ads and no
account. The only thing that ever uses the internet is wallpapers —
downloading a wallpaper (or its thumbnail) from the launcher's own
gallery at sp-dev-22.github.io/wallpapers. Everything else (study,
goals, alerts, backup) is fully offline; nothing else ever leaves
your phone.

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

| Website Gallery (200 wallpapers) |
| --- |
| ![Website wallpaper gallery — beauty and festivals page](docs/screenshots/website-gallery.jpg) |

## Features

- **Aaj ki Checklist** — pick one to three checklist items in the morning, tick them through the
  day, and see "Aaj 2/3 pure" on the Home card. A short focus timer (15 / 25 / 45
  minutes) runs on any picked item, and finishing one unlocks a comedy film from a
  local list — never the same film twice in a week. The streak grows when a whole
  day is done and keeps its best record when one is missed. Two gentle reminders
  (morning and evening) keep it on track. Fully offline, no new permissions.
- **Alerts with target dates** — an exam, a result, an interview: give an alert a target
  date and it shows "12 din baaki" beside it, with a reminder on the day. (v1.29.0: the
  standalone Countdowns feature merged into Alerts.)
- **Progress Bars** — Home shows 7 days of progress (today, the 3 days before and the
  3 after) for Checklist, Study Tasks, Alerts, Study Popups and Focus, each as done/total.
  Swipe to change the day; tap a row to open its screen.
- **Focus** — timed study sessions from a preset (15 / 25 / 45 / 60 min, plus your own),
  from a new study task (created inline in Study Manager), or from any Study Manager task.
  Live timer with pause / resume / stop; finished minutes land on the linked study
  entry subject/topic-wise and show in Progress per day and per subject.
- **Home** — a clock with date, the Alerts widget (custom tags + optional reminders), a
  tasks checklist, a Goals widget you can tick from the home screen, a Study Manager status
  card (progress + what is due in the next 7 days), an optional **search bar** above the
  Favorites bar (with a mic button for voice search), and the Favorites bar itself, pinned
  to the bottom.
- **Favorites bar** — a taskbar-style row at the bottom of Home. It holds **ten slots in
  total** (two rows of five), each one either an app or an app group, and it stays put however many widgets
  are switched on (the widgets scroll above it). Tap a slot to launch, long-press to edit.
- **App groups** — pack up to **four apps into one slot**, so the bar's ten slots can hold
  forty apps. Groups are unnamed: the slot shows the apps' icons in miniature, tap it to
  open them.
- **Real app icons** — the drawer, the Favorites bar and the group sheet use the actual
  launcher icon of each installed app (cached, with a colored initial as fallback).
- **App Drawer** — search, launch, and long-press actions (add to Favorites, app info,
  uninstall). A loading indicator shows while the app list loads, so a first open never
  looks like an empty phone. Long-press an app to see its own shortcuts too — the sheet
  scrolls (max 75% of the screen), so apps like WhatsApp show every shortcut.
- **Custom Tabs** — make up to 20 drawer tabs with your own names and move apps into
  them (long-press an app > Move to tab). Tab names swipe left-right; long-press a tab
  name to rename or delete it. One app sits in only one tab, and the **All Apps** tab
  exists only while some app has no custom tab — once every app is in a tab, it
  disappears.
- **SP Assistant** — one search over everything: apps, contacts (with Call / SMS /
  WhatsApp buttons right on the result, and the same buttons for a bare phone number
  typed with or without country code), files, tasks, notes, study classes and cards —
  plus a built-in calculator with unit conversion (`45*12`, `5 km in m`), voice input,
  and Google / YouTube shortcuts. Which sources take part is up to you, in
  **Search Settings** (the three-dot menu in the search box); permissions are asked
  lazily, only when a search first needs them.
  - **Files search** covers photos, videos, audio and documents. With **All Files
    Access** granted (a system setting, offered in place when it is missing), search
    also walks your storage on demand — no index — and finds files the media store
    never lists.
- **Goals** — a regular-activity tracker. Each goal is either *limited* (a target, e.g.
  2 litres a day) or *unlimited* (no finish line, it just keeps counting). A goal carries
  a starting text and, for limited goals, an end text it switches to when the target is
  reached, a per-tap value, an optional button label, and an optional daily reset. Goals
  appear in a Home widget and are ticked from there; tapping the card opens the Goals
  screen to add, edit, reset or delete them.
- **Calendar** — a month view of everything dated in the app: study deadlines and
  reminders, task due dates and reminders, note reminders and card review days. Tapping
  a row opens the screen that owns it.
- **Study Manager** — a Course › Subject › Topic › Class tree, with deadlines, reminders,
  drag-and-drop reordering, and JSON / text / PDF export. Completing a task clears its
  Reminder & Deadline automatically, and a **Clean** button clears every task's Reminder
  & Deadline in one tap.
- **Quick Time Table** — set a daily study window and, per subject, its duration, rest
  and sessions per day, pick a 1, 3 or 7 day plan, and the app lays it out from your
  un-completed classes, writing each session's reminder and deadline onto the real
  classes. If the day is too short, nothing is generated and the app shows the exact
  calculation instead.
- **Study Popups** — flashcard reminders delivered as notifications through the day: the
  front of the card, a "Show" button to reveal the back, then True / False grading with
  spaced repetition (wrong cards return after 1, 3, 5 and 7 days). Cards are imported
  from JSON files and organized into decks you can switch on or off. Never shown on the
  lock screen.
- **App Lock** — lock any app behind a 4–6 digit PIN: long-press it in the drawer and
  tap "Lock app". The Launcher's own 10 apps lock the same way from their ⋮ menu in
  Settings > Apps — one PIN for both, fingerprint too. A locked app asks for the PIN
  every time it opens (Apps tab, Favorites, Home widget, deep link), and unlocking
  it or changing the PIN needs the current PIN first. The PIN is stored only as a
  secure hash, never in plain text. Locked apps are managed from the search screen's
  menu (**Locked Apps**). Fully offline.
- **Widgets** — exactly eight Home widgets, each switched on or off from its own app's
  ⋮ menu, in this order: Date, Time, Date Opens, Study Manager, Alerts, Checklist,
  Goals, Progress. (v1.29.0: the Countdowns and Banners widgets are gone with those
  features — their data lives in Alerts now.) Tapping the Clock opens the system Clock
  app; tapping the Date opens the in-app Calendar — or the system Calendar app, if
  that is what "Date opens" is set to in the Widgets sheet. Each feature can also get
  its own launcher entry from the same sheet.
- **Apps tab** — Settings > Apps holds exactly ten apps, in this order: Study Manager,
  Study Popups, Goals, Alerts, Checklist, Progress, Focus,
  Mobile Recharge Manager, Expense Manager, QR Scanner.
  (v1.33.0: Ai Auto Reply and Ai Chats are gone.) Each app's ⋮ menu holds its widget
  toggle, Favorites, App Lock, and — for Goals, Alerts, Checklist, Progress and
  QR Scanner — **Export & Share** as Text, JSON or PDF. Study Manager (Share),
  Expense Manager (PDF + Share) and Mobile Recharge Manager (Text + PDF + Share)
  upgraded their internal export instead; Study Popups and Focus have no export.
- **Low Battery Mode** — Settings > Low Battery Mode, its own section separate from
  Automatics. Auto-starts on your set trigger — battery percentage or time duration,
  whichever comes first (default 30% / 10:00 PM to 5:00 AM) — with an Auto Start
  on/off toggle and a manual turn on/off. While on: no wallpaper (neutral colours),
  Night Mode, Diwali animations off, Automatics off, with a notification. When it
  ends (battery recovered, window over, charging, or manual off) everything is
  restored exactly as it was, again with a notification. Survives reboot.
- **Wallpaper colours, no fixed themes** — the launcher's three colour roles (Dark,
  Lite, Lighter) are read from your current wallpaper, so the whole launcher —
  backgrounds, cards, buttons, text — re-colours itself whenever the wallpaper
  changes, by hand or Auto Change. No wallpaper means neutral colours. Day and
  Night Mode both derive from the same three roles.
- **Image Wallpapers** — 50 hand-picked Full HD wallpapers in the app
  (Settings > Wallpapers), chosen from the 200 on the website: nature,
  space, patterns, tech, festivals, daily life and Hindi motivation
  quotes. Download any of them from the launcher's own gallery
  (sp-dev-22.github.io/wallpapers) — full quality, with thumbnails in the
  download list. Your own photo from the gallery works too, no new
  permission — pick one photo to apply at once, or import several at once
  ("Gallery se kayi chuno"): as many as you like, saved into Downloaded,
  where they can be applied, shared, deleted, and auto-rotated like website
  wallpapers. Wallpapers show in light and dark mode, and Auto Change
  Wallpaper (Settings > Automatics) rotates your downloads every hour or
  every day. When an image wallpaper is applied, the Home widgets (Progress,
  Study, Alerts, Tasks) turn transparent like the Goals widget.
- **Backup & Restore** — export and import everything as a single JSON file, plus an
  optional daily automatic backup into a folder you pick. If auto-backup is on but its
  folder is missing or no longer accessible, Settings and the Backup screen say so
  clearly instead of letting backups fail silently.
- **Hidden apps (the vault)** — keep selected apps out of the drawer, behind a four-digit
  PIN. Open them from the search screen's menu (**Hidden Apps**), enter the PIN, and
  switch between the **Manage** tab (hide, unhide, change PIN) and the **Launch** tab
  (start a hidden app **without unhiding it first**).

  The default PIN is `1234`.

## Download

Download the latest APK from the
[Releases page](https://github.com/sp-dev-22/sp-launcher/releases) and install it — every
version is published as its own release, so older builds stay available too.

- Android 7.0 and above (`minSdk` 24), `targetSdk` 37
- Small and light: built to run smoothly on low-RAM phones, including Android Go devices

## Building

```
gradle assembleDebug
```

Kotlin, Jetpack Compose, and no third-party runtime dependencies.

## Card file format

Each file is JSON — either a plain list, or an object with a `cards` list:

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

`front` is required. Give `back` for the answer, or `options` + `correct` (1-based) for an
MCQ and the back is filled in as `Answer: 1) Jupiter`. `q`/`a` are accepted as aliases.

## What's new in 1.38.0

- **System Widgets:** add Android system widgets (Clock, Calendar, Weather...) to
  Home from Settings > System Widgets; remove with the small x on Home.
- **Wallpaper refresh:** the download catalogue is now the best 50 of the
  website's 200 wallpapers. Already-downloaded wallpapers are untouched.
- **QR gallery scan:** decode a QR code from a gallery image (ML Kit, offline),
  with the same result card and actions as camera scanning.
- **Tab reorder:** long-press a custom tab, Reorder, move it left/right.
- **Scrollable popups:** What's New and other popups scroll, large-text safe.
- **English everywhere:** the whole UI is English (global).
- **Low Battery Mode:** separate Battery-trigger and Timer-trigger toggles.
- **System Alerts:** notifications for backup folder problems, backup
  saved/failed, GitHub updates, wallpaper download failures and low storage,
  with a Settings toggle and manual Check for updates.

## What's new in 1.37.0

- **Fixed themes are gone:** launcher colours now come from your wallpaper — Dark,
  Lite and Lighter are read from the current wallpaper, so change the wallpaper
  (by hand or Auto Change) and the whole launcher re-colours itself. No wallpaper
  means neutral colours.
- **Colour roles run everything:** backgrounds, cards, buttons and text all derive
  from Dark / Lite / Lighter, in Day and Night Mode both.
- **Old backups settle in safely:** a backup from a fixed-theme version restores
  without crashing — its old theme setting is skipped and its wallpaper becomes
  the colours.
- **Auto Change Theme is gone** with the fixed themes; Auto Change Wallpaper does
  that job now, colours included. Diwali animations stay, theme-free.

## What's new in 1.36.0

- **App shortcuts scroll now:** long-press an app like WhatsApp and every shortcut is
  reachable — the popup scrolls and never grows past 75% of the screen.
- **App Lock for the Launcher's own apps:** lock any of the 10 Launcher apps from its
  ⋮ menu in Settings > Apps — the same PIN as drawer apps, fingerprint too, asked on
  every open (Apps tab, Favorites, Home widget, deep link).
- **Export & Share in the ⋮ menu:** Goals, Alerts, Checklist, Progress and QR Scanner
  history export and share as Text, JSON or PDF. Study Manager gained Share, Expense
  Manager gained PDF + Share, Mobile Recharge Manager gained Text + PDF + Share
  inside the app. Study Popups and Focus have no export.
- **Low Battery Mode (Settings > Low Battery Mode):** auto-starts on your set battery
  percentage or time duration (default 30% / 10:00 PM to 5:00 AM), or turn it on by
  hand — wallpaper off, Night Mode, Default Theme, Rainbow/Diwali animations off,
  Automatics off, with a notification. When it ends, everything comes back exactly
  as it was.
- **Custom Tabs in the app drawer:** up to 20 tabs with your own names, move apps into
  them (long-press > Move to tab), tab names swipe left-right, one app in only one
  tab, and All Apps stays only while some app has no tab.

## What's new in 1.35.1

- **Wallpapers page is fast now (Settings > Wallpapers)**: the 100-wallpaper list
  loads lazily — only the rows on screen compose and fetch thumbnails, so the page
  opens at once instead of freezing the launcher.
- **Gallery multi-import, fixed**: importing several photos at once is rewritten —
  it decodes from one file descriptor with an ImageDecoder fallback (HEIC photos
  included), and shows progress while it runs, so you can see it working.
- **Wallpaper rule, applied properly**: with a wallpaper on, the Goals card and the
  search bar go transparent too, and the wallpaper shows behind the navigation bar
  — with no wallpaper, everything stays solid as before.
- **Wallpapers travel in backups now**: the backup is a ZIP — current wallpaper,
  downloaded wallpapers and gallery photos, all as files — so a restore on a fresh
  install brings the pictures back. Old JSON backups still restore.

## What's new in 1.35.0

- **100 wallpapers now (Settings > Wallpapers)**: 50 new ones — nature, tech & AI, daily
  life, beauty & festivals, and Hindi motivation quotes — download any of them from the
  website and save it in the launcher.
- **Website and launcher in sync**: the same 100 wallpapers live at
  sp-dev-22.github.io/wallpapers and in the launcher's download list — pick one on
  either side, it is the same picture.
- **Thumbnails for all 100**: every wallpaper in the download list shows a thumbnail, so
  you can pick by look instead of by name.
- **Hindi motivation quotes, now 14 in total**: 10 new quote wallpapers with clear
  Devanagari text — the same clean style as "हार मत मानो".
- **Import your own photos, as many as you like**: pick several photos from the
  gallery at once ("Gallery se kayi chuno") — they are saved into the launcher's
  Downloaded list, so you can apply, share, delete and auto-rotate them just like
  website wallpapers.
- **Transparent widgets with a wallpaper**: when an image wallpaper is applied, the
  Home widgets (Progress, Study, Alerts, Tasks) turn transparent like the Goals
  widget — without a wallpaper they stay solid as before.

## What's new in 1.34.3

- **50 wallpapers now (Settings > Wallpapers)**: 24 new ones — nature, tech & AI, daily
  life, beauty, friendship, and Hindi motivation quotes — download them from the website
  and save them in the launcher.
- **Thumbnails for all 50**: every wallpaper in the download list shows a thumbnail, so
  you can pick by look instead of by name.
- **Hindi motivation quotes with clear Devanagari text**: "हार मत मानो",
  "मेहनत ही सफलता की कुंजी है" and two more — the text renders cleanly on the wallpaper.

## What's new in 1.34.2

- **Bundled wallpapers removed**: the same 16 wallpapers now live only on the website
  (sp-dev-22.github.io/wallpapers); download them into the launcher to use them.
  Downloaded wallpapers are now the only wallpaper source, and Auto Change Wallpaper
  rotates only through them. The app is lighter.

## What's new in 1.34.1

- **CSS wallpapers removed**: image wallpapers are now the only wallpaper system. The
  wallpaper gallery lives on the website (sp-dev-22.github.io/wallpapers) in full
  quality; download any wallpaper into the launcher. Auto Change Wallpaper rotates
  downloaded wallpapers every hour or every day (Settings > Automatics).

## What's new in 1.34.0

- **Image Wallpapers (Settings > Wallpapers)**: 16 AI minimal wallpapers pre-set — Bubbles (Neela, Gulabi, Sunehra, Teal), Diamond, Triangles, Circles, Waves, Mandala Gold, Block Print, Paisley, Rangoli, Dunes, Mountains, Aurora, Lotus. Image wallpaper light aur dark mode dono me dikhta hai, Android jaisa.
- **Gallery se apni photo bhi wallpaper**: system photo picker se chuno — koi nayi permission nahi. Photo par halki scrim rehti hai taaki ghadi aur favorites saaf dikhein. Ek waqt par ek hi wallpaper lagta hai: image chunoge to CSS hat jayega, CSS chunoge to image hat jayega.
- **Wallpapers page ka transparency bug theek hua**: page ab theme background se bhara dikhta hai — peeche Settings ka text dikhna aur overlap hona band. CSS wallpapers waise hi hain, sirf dark mode me.
- **APK me +1.7 MB** (16 images, 1080x1920 par compress); minSdk 24 hi hai, Android 12 Go par waise hi chalega.
- *(v1.34.2: the bundled pre-sets are gone — the same wallpapers now live only on the website.)*

## What's new in 1.33.0

- **Auto Reply + AI Chats hat gaye**: dono apps, bot engine, bot data (profiles, memory,
  logs, AI key/model/prompt, chat history) aur AI-made content poori tarah hataye gaye.
  Update par pehli baar khulte hi purana bot/AI data delete ho jata hai; purane backup ko
  restore karne par bhi wapas nahi aata. Notification badges waise hi kaam karte hain.
- **Notification Texts hat gaya**: har notification ab apna seedha message dikhata hai —
  notifications waise hi aati hain. Update/restore par auto-cleanup purani features ki
  keys (Banners, Countdowns, Smart Suggestion, Notification Texts, bot/AI data) hata
  deta hai; live data (Study, Goals, Alerts, Checklist, Progress, Focus, Recharge,
  Expense, QR history, Favorites, Themes) kabhi nahi chhoota.
- **Themes ab poori colour systems hain**: har theme ke 3 shades — Dark, Lite, Lighter —
  pehle se gehre, aur theme badalte hi wallpaper aur text colour bhi badalte hain.
- **CSS Wallpapers (Settings > Wallpapers)**: 8 pre-set wallpapers (har theme ke liye
  ek), kisi bhi theme ke saath koi bhi wallpaper; apna CSS bhi add kar sakte ho — demo
  CSS copy karke kisi AI ko do, naya CSS banao, yahan paste karo. Tooti CSS error
  dikhakar save hone se mana kar deti hai. Wallpaper sirf dark mode me dikhta hai.
- **Latest versions + Android 12 Go se 17 tak**: AGP 9.5.3, Kotlin 2.5.0, Compose BOM
  2026.11.01, compileSdk 37.2 / targetSdk 37; minSdk 24 hi hai, to Infinix Smart 7 HD
  (Android 12 Go) par waise hi chalega.

## What's new in 1.32.0

- **Auto Reply Memory/Alert/Logs — the real root cause, fixed**: there
  used to be two copies of `LauncherPreferences` — one for the UI, one for
  the bot — each with its own in-memory StateFlows, and no
  SharedPreferences listener anywhere, so the bot's writes never reached
  the screen until a restart or a backup import. That is why logs never
  appeared immediately and all old logs appeared at once after an update,
  for 5-7 versions. Now there is exactly one instance per process
  (`getInstance()` with double-checked locking): the bot's writes update
  the same flow objects the screens collect, so logs, memory and alerts
  appear instantly, no restart needed.
- **Auto-save detection widened**: "kal milna hai", "kal jaana hai",
  "kal lena/bharna/pahunchna/bulana/bhejna/kharidna hai" now save too
  (a date word is still required).
- **Exact-alarm status card in bot settings**: shows whether exact alarms
  are allowed, with a button to the system settings. Without them the
  1-minute reminder runs on an inexact alarm and Doze can delay it. The
  Alerts screen already has the same hint next to reminder pickers.
- **Boot reschedule verified unchanged**: BootReceiver still re-arms
  alerts (and study/task/popup reminders) on boot and app update.

## What's new in 1.31.0

- **Auto Reply bot redesign — per-contact chat**: every contact is its own
  conversation now. On each incoming message the bot gets its system prompt,
  its MEMORY lines and that contact's recent chat history (from the existing
  per-contact log), capped at 10,000 characters total — oldest turns drop
  first, memory outranks chat, the current message is never dropped. A line
  already in memory or recent chat is never saved twice.
- **Auto-save detection v2**: the v1.30.0 bug is fixed — detection no longer
  needs the trigger phrase. "kal fees jama karni hai" (no "yaad rakhna")
  now saves to memory and creates an Alert with a 1-minute reminder, just
  like the explicit trigger does. Plain chat ("kya haal hai", "ok") still
  saves nothing. Toggle: "Important cheez auto-save karo" (default ON).
- **System prompt visible in settings**: the Auto Reply bot's full system
  prompt is shown in its editor (editable, with a "Default par wapas"
  reset), and AI Chats has the same in AI settings. The default prompt
  carries the rule: introduce yourself only the very first time you talk
  to a contact, never again. The engine also never writes an intro into
  its own answer, so the intro goes out exactly once, in the first message.
- **AI Chats memory, unified**: AI memory and bot memory are one store now
  (old ai_memory rows migrate once into the unified bot's global memory).
  AI Chats sends per-chat history + global memory in context under the
  same 10K cap, memory lines are shown in AI settings (view + delete), and
  important things typed in AI Chat auto-save with the same detection v2.

## What's new in 1.30.0

- **Bot auto-save**: the Pending approval list is gone. When the bot spots
  something important in chat ("yaad rakhna, kal 10 baje test hai") it
  saves the line to memory at once and creates an Alert whose reminder
  fires 1 minute later, so nothing important is missed. Toggle: "Important
  cheez auto-save karo" (default ON); OFF means the bot only answers.
- **QR Scanner smart actions**: the result is typed first and the card shows
  the action that fits — UPI Pay, WiFi Connect, Link Browse, 10-digit Call,
  Email Mail, Location Maps; plain text and code get Copy/Share only (code
  is never run, a bare ₹ amount has no payee so no Pay button). WiFi
  passwords are masked on screen. Tapping a history item re-opens its
  result card.
- **QR history per-item clear**: every history item has its own delete
  button now, next to Clear all. (Gallery scan is NOT in this version.)
- **Mobile Recharge validity notifications**: a daily check notifies 1 day
  before and on the day a plan's validity ends; each plan has a "Validity
  reminder" switch (default ON). Tapping the notification opens the
  Recharge Manager.

## What's new in 1.29.0

- **Banners removed, migrated to Alerts**: the Banners feature is gone — no banner
  list, no Home banner card, no banner notifications. Existing banners move into
  Alerts automatically on update (and on backup restore too).
- **Smart App Suggestion removed**: the "SUGGESTED FOR YOU" 3rd row, its Usage Access
  permission and its Settings screen are gone. Favorites are back to 2 rows / 10 slots.
- **Countdowns merged into Alerts**: countdowns now live inside Alerts with a target
  date and days-left ("N din baaki"), instead of a separate app. Old countdowns become
  dated alerts automatically, on update and on backup restore.
- **Auto Reply bot ab ek hi hai**: WhatsApp aur Messages dono par wahi bot jawab deta
  hai — ek hi memory, prompt aur contacts. Alag Study Bot hata diya gaya.
- **Bot smart-save**: bot zaroori baat ("kal 10 baje test hai") Pending me dikhata hai —
  Save, Save+Alert ya Ignore tum chunoge. Bina tumhari haan ke kuch save nahi hota.
- **Naya app: QR Scanner**: QR code scan karo — text ya link copy, open ya share karo.
- **12 apps, 9 settings**: Study Popups, Checklist, Recharge Manager aur Expense Manager
  waise hi alag-alag hain — kuch aur merge nahi kiya gaya.

## What's new in 1.28.1 (crash hotfix)

- **v1.28.0 khulte hi crash hota tha — fix ho gaya**: update ho ya fresh
  install, app open karte hi band ho jaata tha. Wajah: ViewModel ke
  `init` me `refreshSuggestions()` chalta tha, jo Usage Access check
  (`_usageAccessGranted`) ko chhoota tha — lekin wo state `init` ke
  **baad** declare thi, isliye launch par `NullPointerException` aata
  tha. Ab dono states `init` se pehle declare hain, aur khaali app list
  par suggestion refresh Usage Access check se pehle hi ruk jaata hai.
  Iske alawa kuch nahi badla — v1.28.0 ke saare features waise hi hain.

## What's new in 1.28.0

- **Smart App Suggestion ab asli usage se seekhta hai**: pehle sirf
  launcher se khole gaye apps ginay jaate the, isliye suggestion aksar
  khaali ya galat rehta tha. Ab Settings > Smart Suggestions me **Usage
  Access** dein — system ki Usage Access screen khulti hai, ek baar allow
  karte hi launcher pichle 7 din ka sachcha usage (kaun sa app, kitni der)
  padhta hai. Data phone se bahar kabhi nahi jaata. **On/off toggle** bhi
  hai — band karte hi Home ki 3rd row bilkul gayab ho jaati hai; on ho aur
  permission na ho to khaali suggestions ki jagah ek card dikhta hai,
  \"Usage Access dein\", jo seedha system settings kholta hai.
- **Recharge Manager aur Expense Manager ab native hain**: dono HTML
  WebView apps hata diye gaye — ab pure Kotlin + Compose screens hain,
  saare features waise hi (recharge expiry alerts, monthly estimate,
  history; kharcha, Gullak, budget, wallets, tags, summary, JSON
  export/import). Purana WebView data pehli baar update ke baad apne aap
  import ho jaata hai (ek baar ki koshish; na ho to apps khaali khulte
  hain aur JSON backup se restore karna padta hai).
- **Settings > Widgets hata diya**: ab har app ki widget setting usi app
  ki **3-dot menu** me hai — jaise Study Manager > Show Widget / Hide
  Widget. Sirf jin apps ka Home widget hai, unhi ki menu me ye option
  dikhta hai. Date aur Time ab hamesha dikhte hain (unka koi app nahi hai,
  isliye unhe band karne ka raasta nahi raha).
- **App ki Settings bhi 3-dot menu me**: Ai Chats ki Settings (Gemini key,
  model, on/off) ab Ai Chats app ki 3-dot menu > Settings se khulti hai.
  Settings tab se per-app settings hata di — wahan sirf launcher ki apni
  **10 settings** bachi hain: Themes, Automatics, Notification badges,
  Notification Texts, Smart Suggestions, Favorites, Backup & Restore,
  Support the developer, Set Default Launcher, What's New.
- **Tasks aur Checklist ek hi cheez thi — ab sirf ek naam: Checklist**:
  audit me mila ki dono ka ek hi data, ek hi screen aur ek hi list thi,
  bas do jagah do naam the. Ab har jagah — Apps tab, widget, Progress
  Bars (ek hi Checklist bar), notifications, AI — sirf \"Checklist\".
  \"Study Tasks\" alag hai, wo waise hi hai. Koi data nahi badla, koi
  alag Tasks app nahi bana.
- **13 apps, 10 settings**: Study Manager, Study Popups, Goals, Alerts,
  Checklist, Countdowns, Banners, Progress, Ai Auto Reply, Ai Chats,
  Focus, Mobile Recharge Manager, Expense Manager. Kuch hataaya nahi gaya,
  bas jagah badli hai.

## What's new in 1.27.0

- **Smart App Suggestion — 3rd row**: Favorites bar ke neeche ab ek 3rd
  row hai, "SUGGESTED FOR YOU", 5 slots, uske upar ek patli lal line (rainbow
  line jaisi, par lal) taaki pata chale ye alag hai. Pehli 2 rows kabhi nahi
  hilti — sirf ye row badalti hai.
- **Auto suggestion (default ON)**: launcher offline hi seekhta hai — kis
  time kaun sa app kitni baar khola (subah 7 baje BSTC, raat 10 baje
  YouTube). Sirf launcher se khole gaye apps ginay jaate hain, isliye koi
  nayi permission nahi chahiye, aur data phone se bahar kabhi nahi jaata.
- **Manual suggestion**: Settings > Smart Suggestions me apne time windows
  set karo — jaise 7–9 BSTC + Testbook, 2–4 Amazon + Vi + PhonePe. Jo
  window abhi chal rahi hai wo Auto se upar rehti hai; koi window na ho to
  Auto hi row bharta hai.
- **Hidden apps**: Favorites Apps ya Groups ki list me kabhi nahi dikhte,
  lekin Suggestion me Frozen dikhte hain — fake naam "Hidden", thoda blur
  icon. Tap par Hidden Apps PIN ya fingerprint maanga jaata hai; sahi hone
  par app sirf ek baar khulta hai, bahar aate hi wapas hidden, agli baar
  fir PIN.
- **Settings > What's New**: button dabate hi wahi popup dobara khulta hai
  jo update ke baad pehli baar aata hai — sirf dikhane ke liye, koi version
  state nahi badalta.
- **2 naye Launcher apps (bina Home widget)**: Mobile Recharge Manager
  (family recharges, expiry alerts) aur Expense Manager (pocket-money
  kharcha) — dono offline HTML apps, in-app WebView me chalte hain,
  localStorage se data phone me hi save hota hai. Settings > Apps me
  dikhte hain, Favorites me add ho sakte hain, drawer me nahi.
- **Kuch hataaya nahi**: AI Auto Reply aur Progress poori tarah waise hi
  kaam karte hain.

## What's new in 1.26.0

- **Favorites bar ab 10 slots ka**: search bar aur favorites bar ke beech
  saat rang ki patli line hai — us par tap karte hi bar 2 rows (10 slots)
  me khul jaata hai, dobara tap par wapas 1 row (5 slots). Line dikhne me
  patli hai, par uska tap area 24dp hai, to tap karna aasan hai. Pehle wale
  5 favorites waise hi slots 1-5 me rehte hain, aur collapse karne par
  doosri row ki entries kabhi delete nahi hoti.
- **10 groups, 40 apps**: ek group me 4 apps, 10 groups tak — favorites
  bar me zyada se zyada 40 apps. Expanded/collapsed state aur saare slots
  save hote hain, restart aur backup/restore ke baad bhi.
- **Apps tab se Add to Favorites**: Settings > Apps me har ek 11 Launcher
  apps (Study Manager, Study Popups, Goals, Alerts, Checklist, Countdowns,
  Banners, Progress, Ai Auto Reply, Ai Chats, Focus) ki row par ⋮ ya
  long-press karo — "Add to Favorites" se wo Home bar me ek tap ka shortcut
  ban jaata hai. Ai Chats ko Favorites me daalo to Home se ek tap me AI
  Chat khulta hai. Bar full (10 slots) ho to message dikhta hai, tap chup
  chaap drop nahi hota. Favorite hatane se app ya uska data kabhi delete
  nahi hota.
- **Drawer Apps Entries hata diye**: Settings > Widgets se "Launcher
  Entries" wale options poori tarah hata diye gaye — Launcher apps app
  drawer me dikhte hi nahi, isliye unke toggle ka koi matlab nahi tha.
  Pehle se on ki hui entries bhi is version me band ho jaati hain. Baaki
  saare 11 widget toggles waise hi hain.
- **Kuch hataaya nahi**: AI Auto Reply aur Progress poori tarah waise hi
  kaam karte hain.

## What's new in 1.25.0

- **Focus — naya app**: preset (15 / 25 / 45 / 60 min) ya apna preset, naye
  study task se, ya Study Manager ke kisi bhi task par timed focus session.
  Pause, resume, stop — minutes Study Manager aur Progress me judte hain.
- **Progress me Focus section**: 7 din ke sessions, roz ke focus minutes,
  aur subject-wise breakdown — wahi done/total style.
- **AI Chat ab notes, quiz, flashcards aur test bhi banata hai**: chat me
  widget card dikhta hai, tap karte hi apni screen khulti hai — quiz ek-ek
  sawaal (score ke saath), test timed + scored, flashcards palat kar.
- **AI ab Study Popups, Checklist, AI Memory, notification texts aur focus
  sessions me bhi data save kar sakta hai** — bina kisi nayi permission ke.
- **Notification Texts**: har notification ka default text badlo aur
  alternate texts likho — wahi notification subah, dopahar, shaam aur raat
  me alag text ke saath aayega.
- **Auto-Reply Bot memory fix**: har sawaal ab memory me log nahi hota,
  tumhari lines hamesha prompt me rehti hain, aur memory ki har line yahin
  se edit hoti hai.
- **Widgets sirf 11, Apps bhi 11**: Widgets — Date, Time, Date Opens, Study
  Manager, Tasks, Alerts, Checklist, Goals, Banners, Countdowns, Progress.
  Apps — Study Manager, Study Popups, Goals, Alerts, Checklist, Countdowns,
  Banners, Progress, Ai Auto Reply, Ai Chats, Focus.

## What's new in 1.24.0

- **Auto-Reply Bot ab Settings > Apps me hai**: wo ek app hai, setting
  nahi — isliye Apps tab me chala gaya. Settings tab me ab sirf launcher
  ki apni settings hain.
- **Menu khatam, memory hi taakat hai**: bot ab 1/2/3 menu, Notes/Quiz
  options aur quiz bank nahi dikhata. Har bot seedha free-text baat-cheet
  karta hai, aur jawab uski **memory** se banta hai — system prompt,
  about-user aur memory lines Gemini ko bheji jaati hain. "Mujhe Hindi ka
  quiz do" likho to bot quiz bana dega, bina menu ke.
- **Ek app, kai bots**: Messages par "Study Bot" (Pushpendra) ke saath ek
  doosra bot bhi bana sakte ho, WhatsApp par apna "Auto Reply" bot — har
  bot ka apna naam, app, on/off, contacts aur memory. Jo bot pehle match
  karega, sirf wahi jawab dega.
- **Memory tumhare haath me**: bot ki Memory me kuch bhi add karo — jaise
  "Pushpendra ko Hindi me Sangya padhni hai" — bot har jawab me use yaad
  rakhega. Apni likhi memory aur bot ke apne notes, dono delete kiye ja
  sakte hain.
- **Messages double reply fix**: ek hi SMS ka do baar jawab aata tha,
  kyunki SMS broadcast aur Messages notification dono bot ko jagate the.
  Ab har reply ek claim ke saath aata hai — doosra rasta chup rehta hai.
- **"Bhai se baat" ab free text hai**: "bhai se baat karni hai" likhte hi
  bot ruk jata hai aur tumhe nudge milta hai — menu me 5 dabane ki
  zaroorat nahi. Purane bots aur unki memory apne aap naye system me aa
  jayenge.

## What's new in 1.23.2

- **Progress ab Settings > Apps me hai**: app drawer se "Progress" app hata
  diya gaya — ab Settings ke Apps tab me "Progress" se 7-din Progress Bars
  khulte hain. Home widget on/off waise hi Settings > Widgets me hai.
- **WhatsApp bot aur SMS bot bilkul alag**: study menu (Notes, Quiz,
  Question, Fun, Bhai se baat) sirf SMS par Pushpendra ke liye hai. WhatsApp
  par sirf personal baat-cheet hoti hai — kabhi menu nahi aata.
- **Menu repeat band**: Notes ke baad wahi subject/source, sawaal ke baad
  wahi question mode, Fun ke baad wahi fun mode rehta hai. Menu sirf pehli
  baar, "0", "MENU" ya START par aata hai.
- **Lambe jawab, alag messages**: WhatsApp par lambe notes ab chhote hisso
  me, alag-alag messages me aate hain — ek bada bubble nahi.
- **SMS par free text**: menu par kuch bhi likho to seedha uska jawab milta
  hai — menu dobara nahi dikhta.

## What's new in 1.23.1

- **Progress ab ek asli app hai**: app drawer me "Progress" naam se, apne
  alag bar-chart icon ke saath — seedha 7-din Progress Bars khulte hain.
  Home widget band karne se Progress app band nahi hota.
- **Widgets settings ek hi jagah**: purani Widgets settings me hi saare Home
  widget on/off aur launcher entries aa gaye — "Home Widgets" ka duplicate
  option hata diya gaya.
- **Messages app auto-reply fix**: bot ab Reply button ko naam se dhoondhta
  hai — "Mark as read" ko skip karke, chahe wo pehla button ho ya wearable
  actions me chhupa ho. Google Messages aur Samsung Messages bhi cover hain;
  WhatsApp waise hi kaam karta hai.

## What's new in 1.23.0

- **Auto-Reply Bot**: SMS Study Bot (Pushpendra, RBSE Class 6 — menu: Notes,
  Quiz, Question, Fun, Bhai se baat) aur WhatsApp Personal Bot — har ek ka
  alag on/off, trigger aur contacts. Dono **OFF by default** hain.
- **Bhai se baat**: menu me 5 dabate hi bot us contact ke liye ruk jata hai,
  phone vibrate hota hai aur Home par ek banner lagta hai — taaki bhai ki
  baat kabhi miss na ho.
- **Home Widgets on/off**: Progress, Banners, Countdowns, Tasks, Study,
  Alerts, Checklist, Popups, Goals — har Home widget alag se chhupaya ya
  dikhaya ja sakta hai (Settings > Widgets).
- **Har feature ka alag launcher entry**: Progress, Banners, Countdowns,
  Tasks, Study, Alerts, Study Popups aur Goals — har ek app drawer me apni
  entry se seedha khulta hai. Progress ki entry pehle se on hai, baaki
  Settings > Widgets se on hoti hain.
- **Permissions, tabhi jab chahiye**: SMS bot on karne par hi RECEIVE_SMS /
  SEND_SMS maanga jaata hai (replies SMS balance se jaate hain); WhatsApp
  bot ko Notification access chahiye. Dono bot band hon to koi naya
  permission nahi maanga jaata.

## What's new in 1.22.0

- **Progress Bars** (Aaj ka Task widget ki jagah): Home par 7 din ki progress —
  aaj, pichhle 3 din aur agle 3 din — Tasks, Study Tasks, Alerts, Checklist aur
  Study Popups, har ek done/total bar ke saath. Din badalne ke liye swipe karo;
  row par tap karne se uski screen khulti hai. Alerts ka bar matlab hai
  "reminder fired / scheduled that day" (alerts ka koi done flag nahi hota).
  Aaj ka Task ka data (picks, streak, focus) delete nahi hua — sirf Home widget
  badla hai.
- **Banners, kai saare**: Home par ab ek nahi, jitne chaho banners — ek page per
  banner, dots ke saath swipe karo. Banners screen se kisi bhi banner ko Home
  par lagao ya hatao; purana banner naya banner aane par ab nahi hat ta. Delete
  karne par undo bhi aata hai.
- **Countdowns swipeable**: Home par ek countdown per page (pehle sirf 3 rows),
  nearest pehle, beet gaye aakhir me.
- **AI Chat, kai chats**: har chat ka apna naam, apna model aur apni history.
  Nayi chat banate waqt model set karo (preset ya khud likho); baad me chat
  settings se badlo. Purani ek chat "Pehli chat" ban kar migrate ho jaati hai.
- **File attach**: chat me text/JSON/markdown/CSV file attach karo — AI use
  padhkar jawab dega. File ka text sirf us turn ke saath Gemini ko jaata hai.
- **AI Memory**: AI ko tumhare baare me kya yaad rahe — AI Settings > AI Memory
  se dekho, badlo ya hatao. Memory har chat ke system prompt me jaati hai.
- **AI ab aur bana sakta hai**: countdown, banner aur flashcards ke saath task
  (due/priority ke saath), alert (reminder ke saath), study task (course >
  subject > topic > class, deadline ke saath) aur goal bhi — sirf bol do.
- **AI data, do tareeke se**: (1) har chat me tay karo ki kaunsa data use khud
  se bheja jaye — countdowns, tasks, study, alerts, banners, goals, popups
  (default: countdowns, tasks, study); (2) jo data nahi mila, AI use JSON
  `data_requests` se khud maang leta hai aur app use agle turn me bhej deta
  hai. App me koi JavaScript engine nahi hai — ye maang JSON block se hoti hai,
  system prompt hi uska contract hai.

## What's new in 1.21.0

- **Countdowns**: exam, result ya interview ki date daalo — Home par "12 din baaki"
  dikhta hai. Jitne chaaho countdowns, sab ek list me, sabse nazdeek wala upar.
- **Banners**: AI se ya khud banner banao — Home card par, banner list me, aur chaho to
  notification banner ki tarah. Home ka X sirf Home se hatata hai, list me rehta hai.
- **AI Chat**: apni Gemini API key daalo (Settings > AI Assistant) aur padhai, plan,
  doubts — sab ek jagah. Model ka naam preset se chuno ya khud likho, aur "Test
  connection" se key turant check karo. AI **off by default** hai.
- **AI setup, sab ek saath**: chat me hi likho "ek countdown banao" ya "5 flashcards
  banao" — app khud bana deta hai: countdown Home par, banner Home + list + notification
  me, cards Study Popups me naye deck ke roop me.
- **Internet sirf AI ke liye**: pehli baar app me INTERNET permission hai, par sirf chat
  ke liye. AI off ho to koi request nahi jaati; key aur poori chat sirf phone me rehti
  hai. Backup me sab kuch pehle jaisa hi chalta hai.
- **Naya permission koi nahi**: notification ke liye wahi purana permission kaafi hai.

## What's new in 1.19.4

- **Aaj ka Task**: subah 1 se 3 task chuno, din bhar tick karo. Home par ek
  chhota card — progress line "Aaj 2/3 pure" — aur wahi picks Tasks screen par
  bhi dikhte hain (har task par "Aaj" pill). Koi naya database nahi: picks
  sirf existing task ids hain.
- **Motivation with a reward**: task pura karte hi ek best comedy film ka naam
  unlock hota hai — Bollywood aur Hollywood classic comedy ki ek local list
  (naam, saal, ek line me kyun funny). Ek hi film ek hafte me dobara nahi aati,
  aur har pure task par ek nayi film. Reward screen chhoti hai: title, saal,
  ek line, bas.
- **Focus timer**: kisi bhi chune hue task par 15 / 25 / 45 minute ka timer.
  Sirf end time store hota hai, isliye app band karne ya phone sleep hone par
  bhi countdown sahi rehta hai; khatam hone par ek notification aata hai.
- **Streak aur record**: roz sab task pure = streak badhta hai. Chhut gaya to
  streak tootta hai, lekin best streak dikhta rehta hai.
- **Do halke reminders**: subah 08:30 par aaj ke tasks, shaam 19:00 par jo
  bacha hai — guilt nahi, sirf yaad. Naya permission koi nahi.

## What's new in 1.19.2

- **Launcher aur simple ho gaya**: internet permission hat gayi, launcher
  pehle jaisa halka ho gaya.

## What's new in 1.18.0

- **What's New reaches updaters too**: the popup is brand-new in 1.17.0, so
  anyone updating from an older version was mistaken for a fresh install and
  never saw it. Existing user data now tells an update from a fresh install,
  so updaters get the list once after updating.
- **Time Table stays in step**: completing a class clears its Reminder and
  Deadline in Study Manager, but the generated plan kept the stale entry.
  Completing, clearing or deleting a class now drops its plan entries too.
- **Fingerprint unlock fixed**: the button showed, but tapping it failed on
  this phone — v1.17.0 reached the fingerprint prompt by reflection, and that
  path threw. The prompt now uses the supported Builder API on every Android
  11+ device, and failures name their cause instead of a generic message.
- **No more ghost groups**: uninstalling an app left its package in the
  favourite group — the bar said "0 apps" while the editor counted "1 / 4
  selected" with nothing ticked, and a full group locked every row. Removed
  apps are pruned from groups and favourites on uninstall, and a group left
  empty leaves the bar entirely.
- **App Shortcuts**: long-press an app to see its own shortcuts (WhatsApp's
  Camera, for example) at the top of the sheet. Apps with no shortcuts show
  no section at all.
- **Share app**: long-press an app to send its APK to a friend through the
  system share sheet.
- **Notification badges**: unread counts on app icons, in the drawer and the
  favourites bar (a group's badge is its apps' total). Counts only — the
  launcher never reads notification content. Turned on from Settings >
  Notification badges, which opens the system Notification-access screen.
- **Now/Next class strip removed**: Study Manager already shows the classes,
  so the Home strip (and its Widgets toggle) is gone.

## What's new in 1.17.0

- **Transparent screens fixed**: the Alerts and Tasks screens had no background,
  so Home/the Drawer showed through underneath. Both are solid now.
- **Overlay taps stay on the overlay**: taps on an empty part of an open screen
  used to fall through to the page below — a long-press could open a drawer
  app's menu underneath. A touch shield between the pager and the overlays
  swallows those taps now; buttons and scrolling inside the screens work as
  before.
- **Tasks widget opens the Tasks screen**: tapping the widget now opens the
  Tasks screen, like every other widget opens its app. The per-task toggle and
  the quick-add button work as before.
- **Faster drawer**: the app list is cached on disk, so the drawer opens
  instantly on a cold start and refreshes quietly underneath. Installing,
  removing or changing an app drops the cache, so the list never goes stale.
- **Reminders ring exactly on time**: study, alert, task and popup reminders
  use exact alarms when the system allows them, with the old inexact alarm as
  a fallback. When a reminder is set without the permission, a hint offers the
  one-tap enable in Settings — reminders are never blocked.
- **Fingerprint unlock**: Hidden Apps and App Lock can be opened with a
  fingerprint instead of the PIN (when the device supports it). The PIN always
  stays available, and setting the first App Lock PIN still needs typing.
- **Now/Next class on Home**: the Time Table's current and next class show in
  a strip below the clock (free periods shown honestly as free). Tapping it
  opens the Time Table; it hides itself when there are no more classes today,
  and the Widgets sheet can switch it off.
- **What's New popup**: after an update, a short list of what changed shows
  once — and never again for that version.

## What's new in 1.16.0

- **Alerts and Tasks are proper screens now**: the Apps tab, the Home widgets,
  Search results and Calendar events all open full Alerts and Tasks screens
  instead of the Widgets sheet's sections. The Widgets sheet is widget settings
  only (visibility toggles and "Date opens"). Same data, same reminders —
  nothing moves and nothing needs migrating. The Tasks screen also gains the
  complete toggle the sheet never had (tap the circle before a task).

## What's new in 1.15.0

- **Settings in two tabs**: **Settings** (Themes, Automatics, Widgets, Favorites,
  Backup & Restore, Support, Set Default Launcher) and **Apps** (Study Manager,
  Alerts, Tasks, Study Popups, Goals). Alerts and Tasks open the Widgets sheet on
  their own section.
- **Ocean and Winter merged into Ocean**: the two palettes looked all but identical,
  so Winter is gone — anyone who had Winter saved now gets Ocean, and the frost wash
  and snowfall left with it. The Rainbow wash and animations are untouched.
- **Shorter theme names**: Saffron Orange is now Orange, Seattle Grey is now Grey.
- **Date widget choice**: tapping the Date opens the in-app Calendar as before — or
  the system Calendar app, if that is what "Date opens" is set to in the Widgets
  sheet. Tapping the Clock now opens the system Clock app (it did nothing before).
- **Vault without commands**: the `vault <pin>` / `apps <pin>` search commands are
  gone. The search screen's three-dot menu now holds Search Settings, Hidden Apps
  (PIN first, then Manage / Launch tabs) and Locked Apps.

## What's new in 1.14.0

- **Winter theme**: a cool frost palette (ice-blue and slate) with a soft static
  background — no battery cost. The Rainbow theme and the new Winter theme both take
  part in automatic theme change now.
- **App Lock**: lock any app behind a 4–6 digit PIN from the drawer's long-press menu.
  The PIN is stored only as a secure hash, and unlocking or changing it needs the
  current PIN first. Managed from **Settings > App Lock**.
- **Lighter theme animations, off by default**: the Diwali lamps, rockets and stars
  and a light snowfall are back in a cut-down form (fewer particles, about 30 frames
  per second), on the Home screen only, only with their own theme, and paused while
  Battery Saver is on. Switch them on in **Settings > Automatics**.

## What's new in 1.13.0

- **Files search is complete now**: with All Files Access, search walks your storage on
  demand and finds documents and every other file type — results stream in with a
  "Searching files…" indicator.
- **Home search bar**: the search box also lives on the Home screen, above the Favorites
  bar. Tap it to search; tap its mic to search by voice straight away. It can be hidden
  in Search Settings.
- **Loading indicators** while the app list loads on Home and in the Drawer.
- **Backup hints**: when auto-backup is on but no usable folder is selected (for example
  after a restore, or if the folder was deleted), Settings and the Backup screen tell
  you, and "Backup now" explains exactly what is wrong.
- **Clearer English throughout the app** for users everywhere.

## Notes

- The only feature that uses the network is wallpapers: downloading a wallpaper (or its
  thumbnail) from the launcher's own gallery at sp-dev-22.github.io/wallpapers. The AI
  chat that used to need the internet is gone since v1.33.0; everything else is fully
  offline and nothing else ever leaves your phone.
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
