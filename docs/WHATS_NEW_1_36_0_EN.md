# What's New in 1.36.0 (Upcoming Release)

English What's New for the v1.36.0 release page and the in-app What's New
popup. Five future-list items in one release: §22 App Shortcuts Scroll
Fix, §23 App Lock for the Launcher's Apps, §24 Export & Share, §25 Low
Battery Mode and §26 Custom Tabs in the App Drawer. (§21 System Widgets
Support comes in a later version.)

- **App shortcuts scroll now:** long-press an app like WhatsApp and every
  shortcut is reachable — the popup scrolls and never grows past 75% of
  the screen, so no shortcut is cut off any more.
- **App Lock for the Launcher's own apps:** lock any of the 10 Launcher
  apps from its ⋮ menu in Settings > Apps. It uses the same PIN as the
  drawer App Lock (set on first lock if you have none), fingerprint
  works too, and the PIN is asked on **every** open — from the Apps tab,
  Favorites, a Home widget tap or a deep link. Locked Launcher apps are
  listed in App Lock management (search menu > Locked Apps) next to the
  locked drawer apps.
- **Export & Share in the ⋮ menu:** Goals, Alerts, Checklist, Progress
  and QR Scanner history export and share as **Text, JSON or PDF** from
  each app's ⋮ menu in Settings > Apps. Apps that already had their own
  export keep it inside the app, upgraded instead of duplicated: Study
  Manager gained **Share**, Expense Manager gained **PDF + Share**, and
  Mobile Recharge Manager gained **Text + PDF + Share**. Study Popups
  and Focus have no export.
- **Low Battery Mode (Settings > Low Battery Mode):** auto-starts on the
  trigger you set — battery percentage **or** time duration, whichever
  comes first (default 30% / 10:00 PM to 5:00 AM) — and auto start can
  be turned off; you can also turn the mode on or off by hand. While it
  is on: no wallpaper, Night Mode, Default Theme (bright themes like
  Pink and Green switch away), Rainbow/Diwali animations off and
  Automatics off — with a notification when it turns on. When it ends
  (battery back above the level, the time window ends, charging starts,
  or you turn it off), everything is restored exactly as it was, again
  with a notification. The state survives a reboot.
- **Custom Tabs in the app drawer:** make up to **20 tabs** with your own
  names and move apps into them (long-press an app > Move to tab > New
  tab…). Tab names swipe left-right above the grid; long-press a tab
  name to rename or delete it. One app sits in only one tab. The
  **All Apps** tab exists only while at least one app has no custom tab
  (it holds exactly those apps) — once every app is in a tab, All Apps
  disappears. Hidden apps, locked apps, badges and search behave as
  before, and Launcher apps never appear in the drawer or its tabs.

## Notes for the release page

- No new permission, no account, no new dependency. `minSdk` stays 24;
  built to stay light on low-RAM phones, including Android 12 Go.
- App Lock uses one PIN for drawer apps and Launcher apps together,
  stored only as a secure hash; fingerprint is offered wherever the
  device supports it, and the PIN always stays available.
- Custom tabs, locked Launcher apps and Low Battery Mode settings all
  travel in the launcher backup like every other setting.
- System Widgets Support (§21) is **not** in this version.
