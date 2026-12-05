# What's New in 1.35.0 (Upcoming Release)

English What's New for the v1.35.0 release page and the in-app What's New
popup (translate the Hinglish in-app list from this when the version bumps).
The wallpaper count goes from 50 to 100 — 50 new wallpapers, generated the
same way as the 50 before, on the same website gallery.

- **100 wallpapers now (Settings > Wallpapers):** 50 new ones — nature, tech & AI, daily life, beauty & festivals, and Hindi motivation quotes — download any of them from the website and save it in the launcher
- **Website and launcher in sync:** the same 100 wallpapers live at sp-dev-22.github.io/wallpapers and in the launcher's download list — pick one on either side, it is the same picture
- **Thumbnails for all 100:** every wallpaper in the download list shows a thumbnail, so you can pick by look instead of by name
- **Hindi motivation quotes, now 14 in total:** 10 new quote wallpapers with clear Devanagari text — the same clean style as "हार मत मानो"
- **Import your own photos, as many as you like:** pick several photos from the gallery at once ("Gallery se kayi chuno") — they are saved into the launcher's Downloaded list, so you can apply, share and auto-rotate them just like website wallpapers
- **Transparent widgets with a wallpaper:** when an image wallpaper is applied, the Home widgets (Progress, Study, Alerts, Tasks) turn transparent like the Goals widget — without a wallpaper they stay solid as before
- **Wallpaper behind the Favorites bar and status bar:** when an image wallpaper is applied, it shows behind the Favorites bar and the status bar too — without a wallpaper, everything stays solid as before

## Notes for the release page

- Full HD (1080×1920) JPGs, same as the first 50.
- No new permission, no account, nothing leaves the phone except the wallpaper download itself.
- Auto Change Wallpaper (Settings > Automatics) rotates through whatever you have downloaded, same as before — now from a bigger pool.
- Catalogue source of truth: `app/src/main/java/com/example/data/model/ImageWallpapers.kt` (`WEBSITE_WALLPAPERS`), generated from the website's `wallpapers.json` at release time — the launcher does not fetch the list at runtime.
