# What's New in 1.35.1 (Upcoming Release)

English What's New for the v1.35.1 release page and the in-app What's New
popup. A bug-fix release for the phone test of v1.35.0 — no new wallpapers.

- **Wallpapers page is fast now (Settings > Wallpapers):** the 100-wallpaper list loads lazily — only the rows on screen compose and fetch thumbnails, so the page opens at once instead of freezing the launcher (sometimes with an ANR: wait / close)
- **Gallery multi-import, fixed:** importing several photos at once is rewritten — it decodes from one file descriptor with an ImageDecoder fallback (HEIC photos included), and shows progress while it runs, so you can see it working
- **Wallpaper rule, applied properly:** with a wallpaper on, the Goals card and the search bar go transparent too, and the wallpaper shows behind the navigation bar — with no wallpaper, everything stays solid as before
- **Wallpapers travel in backups now:** the backup is a ZIP — current wallpaper, downloaded wallpapers and gallery photos, all as files — so a restore on a fresh install brings the pictures back. Old JSON backups still restore.

## Notes for the release page

- All 100 wallpapers stay — nothing was removed to fix the slow page.
- No new permission, no account.
- The middle of the wallpaper scrim is slightly stronger now, so big quote text does not punch through the transparent widgets.
