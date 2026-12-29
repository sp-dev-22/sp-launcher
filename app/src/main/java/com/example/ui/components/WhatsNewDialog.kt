package com.example.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The What's New popup (v1.17.0): shown once after an update, never again until
 * the next one. The list is hardcoded per version — update it when the version
 * changes. Dismissing by any means (Got it, Back, tap outside) records the
 * version, so it can never re-show for the same version.
 */
@Composable
fun WhatsNewDialog(
    versionName: String,
    cleanupNote: String? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "What's new in $versionName",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            // §28: the notes scroll inside a 70%-of-screen cap; the
            // title and "Got it" stay fixed and always reachable.
            Column(modifier = Modifier.scrollablePopupContent()) {
                Text(
                    "This update brings:",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                WHAT_S_NEW_1_44_0.forEach { line ->
                    Text("- $line", fontSize = 13.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                }
                // v1.33.0: what the upgrade cleanup removed, if anything.
                if (!cleanupNote.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        cleanupNote,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("whats_new_dismiss")
            ) { Text("Got it") }
        }
    )
}

private val WHAT_S_NEW_1_44_0 = listOf(
    "Safety update 🛡️: restoring a backup now checks the file first and asks before replacing your data. A wrong or damaged file can no longer wipe the launcher or make it crash again and again",
    "Hidden apps stay hidden: they no longer show or launch from Favorites or groups, and they come back exactly where they were when you unhide them. An empty Favorites bar also stays empty now",
    "App Lock is stronger: Calendar, Export, Share and Import can no longer bypass a locked app. PINs are stored with stronger protection, repeated wrong PINs wait a little, and backups never carry your PIN secrets",
    "Study minutes from Focus are now saved properly and stay after a restart. Study Popup notifications can no longer mark the wrong card",
    "Auto-backup is safer: the new backup is written and checked before old backups are removed, so a failure cannot leave you with no backup. Expense piggy-bank edits also keep every rupee accounted for"
)

private val WHAT_S_NEW_1_43_0 = listOf(
    "Focus clock, your choice ⏳🕐: the floating timer now comes in three faces — Hourglass, Digital Clock and Analog Clock. Pick in Focus > FOCUS CLOCK; the same notification (Show/Hide, Close, Change breaks), drag and battery-saving Hide work for all three, and changing style never disturbs a running session",
    "The hourglass is half the size now and its sand stays inside the glass — no more sand spilling over the whole floating area. Vibration is gone completely: breaks and session end are silent",
    "Study Popups, two ways 📚: cards can now float over other apps in a small transparent window (Study Popups > DELIVERY > Overlay Window) — Show reveals the answer, True/False mark it, ✕ closes without marking, and it never shows on the lock screen. Notification delivery stays the default, exactly as before"
)

private val WHAT_S_NEW_1_42_0 = listOf(
    "🎉 2027 Special: 27 brand-new premium wallpapers, made only for 2027 — one applies itself after this update (your old wallpaper stays safe in Downloaded), the other 26 wait in Settings > Wallpapers. The old 30 Premium leave the download list only; everything you already downloaded stays exactly as it is",
    "Focus hourglass ⏳: start a Focus session and tap Show hourglass — a small sand hourglass floats over other apps, draining with your timer. Drag it anywhere, double-tap to spin it, tap it to return to Focus. Its fixed notification has Show/Hide, Close and Change; Change gives Short (5m) and Long (10m) breaks that pause your focus and resume it automatically",
    "Your Focus timer now survives the app being killed: reopen SP Launcher and the session is still there — or already recorded if its time ran out. Break time never counts as study time",
    "🛡️ Cyber Security Alert: a short stay-safe guide against OTP, UPI and fake-call fraud — always in Settings, below What's New. In January 2027 a greeting letter from SP DEV 22 also greets you once"
)

private val WHAT_S_NEW_1_41_0 = listOf(
    "Every app icon now shows in the drawer: if an app has two icons (like SP WEB OS and SP Browser), both appear, and each opens its own screen. Favorites, groups, custom tabs, App Lock and search all know the two icons apart — your old favorites and tabs stay on the same icon as before",
    "Search is fast again: typing no longer waits while thousands of study classes are scanned — results come from a ready index in the background, same results as before",
    "Favorites bar now has 3 rows: tap the rainbow line to cycle 1, 2, 3 rows — 15 slots in all. The row count you leave it on is remembered",
    "Appearance: Themes, Automatics and Low Battery Mode are now one screen (Settings > Appearance), in sections. Nothing about how they work has changed — and while Low Battery Mode is on, the screen says plainly that it is overriding wallpaper, Night Mode and animations",
    "Downloaded wallpapers: long-press a wallpaper (or tap Select) to tick several, then delete them together with one confirmation. Nothing is ever deleted automatically",
    "Save wallpapers to your gallery: save one, a selection, or all downloaded wallpapers at once into Pictures/SP Launcher — already-saved ones are skipped, never duplicated, and no new permission is asked"
)

private val WHAT_S_NEW_1_40_0 = listOf(
    "Every Launcher app now has its own Import, Export and Share in its three-dot menu (Settings > Apps) — Study Manager, Study Popups, Goals, Alerts, Checklist, Progress, Focus, Mobile Recharge Manager, Expense Manager and QR Scanner",
    "Only two file formats now: Export saves a JSON backup of that one app, Import reads a JSON backup back, and Share sends a PDF. The old Text format and the export buttons inside the apps are gone — everything is in the three-dot menu",
    "Import merges, it never overwrites: importing a backup only adds what is missing. Your completed study classes, ticks and progress already on the phone always stay exactly as they are, so a fresh Study Manager file with new topics is safe to import again and again",
    "Drawer: while scrolling All Apps, the category whose apps are in the middle of the screen is now highlighted, and its button auto-scrolls into view in the category row"
)

private val WHAT_S_NEW_1_39_0 = listOf(
    "All Apps category sections: the All Apps tab in the app drawer now shows every app in one scrollable list, grouped under its tab's section (apps with no tab sit under Other Apps). Tap a section chip above the grid to jump straight to that section",
    "Study Manager colours fade by level: Subject cards are the deepest theme colour, Topic lighter, Class lightest — so you can tell the level at a glance. Completed and missed marks stay as clear as before",
    "Delete downloaded wallpapers: every wallpaper in the Downloaded list now has a delete button (with confirmation). Nothing is ever deleted automatically — only when you tap delete",
    "Wallpaper refresh: the download list is now only the 30 Premium photographic wallpapers from the website's 300 new photographic wallpapers — the old drawing wallpapers are gone from the website. Wallpapers you already downloaded stay exactly as they are"
)

private val WHAT_S_NEW_1_38_0 = listOf(
    "System Widgets: add Android system widgets — Clock, Calendar, Weather and more — to Home from Settings > System Widgets. Tap + to add, tap the small x on Home to remove",
    "Wallpaper refresh: the download list is now the best 50 wallpapers from the website's 200. Wallpapers you already downloaded stay exactly as they are — nothing is deleted",
    "QR Scanner can scan from the gallery: pick an image with a QR code and get the same result card and actions as a camera scan",
    "Custom Tabs can be reordered: long-press a tab, tap Reorder, and move it left or right",
    "Popups scroll properly now, even with large text — nothing gets cut off",
    "The whole app is in English now, for users everywhere",
    "Low Battery Mode has separate Battery and Timer trigger toggles — use either one, both, or neither",
    "System Alerts: notifications for auto-backup folder problems, backup saved/failed, new updates on GitHub, wallpaper download failures and low storage — with a toggle in Settings, plus a manual Check for updates"
)

private val WHAT_S_NEW_1_37_0 = listOf(
    "Fixed themes are gone: the launcher colours now come from your wallpaper — Dark, Lite and Lighter are read from the current wallpaper, so change the wallpaper (by hand or Auto Change) and the whole launcher re-colours itself. No wallpaper means neutral colours",
    "The three colour roles now truly run the whole launcher: backgrounds, cards, buttons and text all derive from Dark / Lite / Lighter, in Day and Night Mode both — no more colours that belong to no theme",
    "Old backups settle in safely: a backup from a fixed-theme version restores without crashing — its old theme setting is skipped and its wallpaper becomes the colours",
    "Auto Change Theme is gone with the fixed themes; Auto Change Wallpaper does that job now, colours included. Diwali animations stay, now independent of any theme, and Low Battery Mode restores your wallpaper colours when it ends"
)

private val WHAT_S_NEW_1_36_0 = listOf(
    "App shortcuts scroll now: long-press an app like WhatsApp and every shortcut is reachable — the popup scrolls and never grows past 75% of the screen",
    "App Lock for the Launcher's own apps: lock any of the 10 Launcher apps from its ⋮ menu in Settings > Apps — the same PIN as drawer apps, fingerprint too, asked on every open",
    "Export & Share in the ⋮ menu: Goals, Alerts, Checklist, Progress and QR Scanner history export and share as Text, JSON or PDF. Study Manager gained Share, Expense Manager gained PDF + Share, and Mobile Recharge Manager gained Text + PDF + Share inside the app",
    "Low Battery Mode (Settings > Low Battery Mode): auto-starts on your set battery percentage or time duration (default 30% / 10:00 PM to 5:00 AM), or turn it on by hand — wallpaper off, Night Mode, Default Theme, Rainbow/Diwali animations off, Automatics off, with a notification. When it ends, everything comes back exactly as it was",
    "Custom Tabs in the app drawer: make up to 20 tabs with your own names and move apps into them (long-press an app, Move to tab) — tab names swipe left-right, one app sits in only one tab, and the All Apps tab stays only while some app has no tab"
)

private val WHAT_S_NEW_1_19_2 = listOf(
    "Launcher aur simple ho gaya hai."
)

private val WHAT_S_NEW_1_21_0 = listOf(
    "Countdowns: exam, result, interview ki date daalo — Home par \"12 din baaki\" dikhta hai. Jitne chaaho, sab ek list me.",
    "Banners: AI se ya khud banner banao — Home card par, banner list me, ya notification banner ki tarah.",
    "AI Chat: apni Gemini API key daalo (Settings > AI Assistant) aur padhai, plan, doubts — sab ek jagah. AI off by default hai.",
    "AI setup: chat me hi likho \"ek countdown banao\" ya \"5 flashcards banao\" — app khud bana deta hai: countdown Home par, cards Study Popups me, banner Home par.",
    "Model ka naam preset se chuno ya khud likho (gemini-2.5-flash / gemini-2.5-pro). \"Test connection\" se key turant check ho jaati hai.",
    "Internet sirf AI ke liye hai. Jab tak AI on na karo, app bilkul offline rehta hai — key aur chat sirf is phone me."
)

private val WHAT_S_NEW_1_35_1 = listOf(
    "Wallpapers page ab fast hai (Settings > Wallpapers): 100 wallpapers ki list ab lazy load hoti hai — khulte hi atakna band, thumbnails sirf wahi load hote hain jo screen par dikhte hain",
    "Gallery se kayi photos ab pakka add hoti hain — import dobara likha gaya hai (HEIC jaisi photos bhi), aur import hote waqt progress dikhta hai, to pata chalta hai kaam chal raha hai",
    "Wallpaper rule ab sahi se lagu hai: wallpaper laga ho to Goals card aur Search bar bhi transparent, aur navigation bar ke peeche bhi wahi wallpaper — bina wallpaper ke sab solid",
    "Backup me ab wallpapers bhi hain: current wallpaper, downloaded wallpapers aur gallery photos — sab files ke saath backup hoti hain, restore par wapas aa jati hain"
)

private val WHAT_S_NEW_1_35_0 = listOf(
    "Wallpaper gallery 100 ki ho gayi (Settings > Wallpapers): 50 naye — nature, tech & AI, daily life, beauty & festivals aur Hindi motivation quotes — website se download karke save karo",
    "Website aur launcher ab ek jaise hain: wahi 100 wallpapers website par aur download list me — dono taraf wahi picture",
    "Download list me saare 100 wallpapers thumbnails ke saath dikhte hain",
    "Hindi motivation quotes ab 14 hain — 10 naye, saaf Devanagari text ke saath",
    "Gallery se kayi photos ek saath add karo (\"Gallery se kayi chuno\") — jitni chaho, Downloaded me save hoti hain, lagao, share karo, auto-change me bhi ghumti hain",
    "Wallpaper laga ho to Home widgets (Progress, Study, Alerts, Tasks) Goals jaisa transparent dikhte hain — bina wallpaper ke waise hi solid",
    "Wallpaper laga ho to Favorites bar aur status bar ke peeche bhi wahi wallpaper dikhta hai — bina wallpaper ke sab waise hi solid rehta hai"
)

private val WHAT_S_NEW_1_34_3 = listOf(
    "Wallpaper gallery 50 ki ho gayi (Settings > Wallpapers): 24 naye — nature, tech & AI, life, beauty, friendship aur Hindi motivation quotes — website se download karke save karo",
    "Download list me saare 50 wallpapers thumbnails ke saath dikhte hain",
    "Hindi motivation quotes par saaf Devanagari text hai — \"हार मत मानो\" jaise quotes"
)

private val WHAT_S_NEW_1_34_2 = listOf(
    "Bundled wallpapers hat gaye (Settings > Wallpapers): wahi 16 wallpapers ab sirf website par hain — sp-dev-22.github.io/wallpapers se download karke launcher me save karo, Downloaded list se lagao. App halka ho gaya",
    "Downloaded wallpapers hi ab wallpaper ka ekmatra source hain, aur Auto Change Wallpaper bhi sirf unhi me ghumta hai. Gallery se apni photo lagana waise hi chalta hai",
    "Agar pehle koi bundled wallpaper laga tha, to update par plain background ho jayega — Downloaded se dobara chun lo"
)

private val WHAT_S_NEW_1_34_1 = listOf(
    "CSS Wallpapers hat gaye: image wallpapers hi ab wallpaper system hain — website se download karke launcher me save karo",
    "Wallpaper gallery website par hai — sp-dev-22.github.io/wallpapers: wahi 16 wallpapers, full quality, download karke launcher me save karo",
    "Auto Change Wallpaper: Downloaded wallpapers har 1 ghante ya roz badalte hain (Settings > Automatics)"
)

private val WHAT_S_NEW_1_34_0 = listOf(
    "Image Wallpapers aa gaye (Settings > Wallpapers): 16 AI minimal wallpapers — bubbles, shapes, mandala, rangoli, pahad, aurora aur bhi — light aur dark mode dono me dikhte hain",
    "Gallery se apni photo bhi wallpaper bana sakte ho — system photo picker, koi nayi permission nahi. Ek waqt par ek hi wallpaper lagta hai: image chunoge to CSS hat jayega",
    "CSS Wallpapers waise hi hain — sirf dark mode me. Wallpapers wala page ab transparent nahi hai: peeche Settings ka text dikhna band",
    "Image wallpaper par halki scrim rehti hai taaki ghadi aur favorites saaf dikhein"
)

private val WHAT_S_NEW_1_33_0 = listOf(
    "Auto Reply + AI Chats poori tarah hat gaye — apps, bot, bot data (memory, logs, AI key, chat history) sab gaya. Update par purana bot/AI data khud delete ho jata hai; purane backup se bhi wapas nahi aata",
    "Notification Texts hat gaya — notifications ab seedha message dikhati hain, waise hi aati hain. Badges waise hi kaam karte hain",
    "Har theme ab poori colour system hai — Dark, Lite, Lighter, pehle se gehre; theme badalte hi wallpaper aur text colour bhi badalte hain",
    "CSS Wallpapers aa gaye (Settings > Wallpapers): 8 pre-set wallpapers, kisi bhi theme ke saath koi bhi wallpaper; demo CSS se AI se naya banwakar apna bhi add karo. Wallpaper sirf dark mode me dikhta hai",
    "Latest versions: AGP 9.5.3, Kotlin 2.5.0, Compose BOM 2026.11.01, Android 17 tak support; minSdk 24 hi hai, Android 12 Go phone par waise hi chalega"
)

private val WHAT_S_NEW_1_32_0 = listOf(
    "Auto Reply Memory/Alert/Logs ka asli bug theek hua: ab app me LauncherPreferences ki sirf ek copy banti hai — bot jo memory/log/alert likhta hai, wahi turant screen par dikhta hai, restart kiye bina. Pehle do alag copies thi, isliye logs turant nahi dikhti thi aur update ke baad purani logs ek saath dikhti thi",
    "Auto-save ab aur chauda hai: \"kal milna hai\", \"kal jaana hai\" jaisi baatein bhi save hoti hain aur 1 minute baad Alert aata hai — date word abhi bhi chahiye",
    "Bot ki settings me exact-alarm status card: dikhta hai exact alarms on hain ya off, aur ek tap se system settings khul jati hain. Bina exact alarms ke 1 minute wala reminder Doze me late ho sakta hai",
    "Boot par alerts pehle jaise hi reschedule hote hain — phone restart ke baad bhi reminder chhootta nahi"
)

private val WHAT_S_NEW_1_31_0 = listOf(
    "Auto Reply bot ab har contact ki chat yaad rakhta hai: har message par bot ko system prompt, memory aur us contact ki purani baatein bheji jati hain (10,000 characters tak), to bot pehle ki baat bhoolta nahi",
    "Auto-save ab trigger phrase ke bina bhi kaam karta hai: \"kal fees jama karni hai\" jaisi baat par bhi memory save hoti hai aur 1 minute baad Alert aata hai — \"yaad rakhna\" bolna zaroori nahi",
    "Bot ka system prompt ab settings me dikhta hai — badal sakte ho, aur \"Default par wapas\" se wapas la sakte ho. Default prompt me rule hai: pehli baar parichay do, uske baad kabhi nahi",
    "AI Chats ka system prompt bhi settings me dikhta hai (editable + reset), aur uski memory ab Auto Reply bot ke saath shared hai — ek hi memory, dono jagah",
    "AI Chats me bhi zaroori baat auto-save hoti hai, aur lambi chat me purane turns 10,000 characters ke andar rakhe jate hain"
)

private val WHAT_S_NEW_1_30_0 = listOf(
    "Auto Reply bot ab approval ka intezaar nahi karta: 'kal 10 baje test hai' jaisi zaroori baat turant memory me save hoti hai aur 1 minute baad Alert se yaad dilata hai — Pending list khatm",
    "QR Scanner ab smart hai: UPI par Pay, WiFi par Connect, link par Browse, number par Call, email par Mail — har type ke liye sahi button. WiFi password screen par masked dikhta hai",
    "QR history me har item par apna delete button — ek scan hatane ke liye poori history clear nahi karni padegi",
    "Mobile Recharge: validity khatm hone se 1 din pehle aur khatm hone wale din notification aayega — har plan par on/off switch hai, default ON"
)

private val WHAT_S_NEW_1_29_0 = listOf(
    "Safai update: Smart App Suggestion hata diya — Home par wapas sirf 2 favorites rows, koi 3rd row ya lal line nahi",
    "Banners aur Countdowns ab alag feature nahi hain — dono Alerts me aa gaye. Purane banners aur countdowns apne aap Alerts ban gaye hain; countdown wale alert me target date ke saath 'N din baaki' dikhta hai",
    "AI Chats aur Auto Reply bot ab Alerts banate hain — countdown ya banner nahi. Chat me likho 'RRB exam ka alert banao' to target date ke saath alert ban jata hai",
    "Auto Reply bot ab ek hi hai — WhatsApp aur Messages dono par wahi bot jawab deta hai, ek hi memory aur contacts se",
    "Bot ab zaroori baat khud suggest karta hai: 'kal 10 baje test hai' jaisi baat Pending me aayegi — Save, Save+Alert ya Ignore tum chunoge, bina tumhari haan ke kuch save nahi hoga",
    "Naya app: QR Scanner — QR code scan karo, text ya link copy, open ya share karo",
    "12 apps, 9 settings — Study Popups, Checklist, Recharge Manager aur Expense Manager waise hi alag-alag hain"
)

private val WHAT_S_NEW_1_28_0 = listOf(
    "Smart App Suggestion ab asli usage se seekhta hai: Settings > Smart Suggestions me Usage Access dein, to Home ki 3rd row aapke sach me use kiye gaye apps dikhayegi. Toggle se band bhi kar sakte hain — band ho to row bilkul gayab",
    "Mobile Recharge Manager aur Expense Manager ab native apps hain — HTML hata diya gaya. Purana data pehli baar khulte hi apne aap aa jata hai",
    "Settings > Widgets hata diya: ab har app ki widget setting usi app ki 3-dot menu me hai — jaise Study Manager > Show Widget / Hide Widget. Sirf jin apps ka widget hai, unhi me dikhta hai",
    "App ki Settings bhi ab usi app ki 3-dot menu me hai — Ai Chats > Settings. Settings tab me sirf launcher ki apni 10 settings bachi hain",
    "Tasks aur Checklist ek hi cheez thi — ab sirf ek naam: Checklist. Progress Bars me bhi ek hi Checklist bar hai",
    "13 apps, 10 settings — kuch hataaya nahi gaya, bas jagah badli hai"
)

private val WHAT_S_NEW_1_27_0 = listOf(
    "Smart App Suggestion: Home par 3rd row \"SUGGESTED FOR YOU\" — 5 slots, upar lal line. Pehli 2 rows kabhi nahi hilti, sirf ye row badalti hai",
    "Auto suggestion (default ON): launcher offline hi seekhta hai — subah 7 baje BSTC, raat 10 baje YouTube, time + kitni baar khola, dono se. Data phone se bahar nahi jata",
    "Manual suggestion: Settings > Smart Suggestions me apne time set karo — jaise 7–9 BSTC/Testbook, 2–4 Amazon/Vi/PhonePe. Manual window Auto se upar rehta hai",
    "Hidden apps Favorites ya Groups ki list me kabhi nahi dikhte, lekin Suggestion me Frozen dikhte hain — \"Hidden\" naam, blur icon, tap par PIN ya fingerprint, sirf ek baar khulta hai",
    "Settings me \"What's New\" button: dabate hi wahi popup dobara khulta hai jo update ke baad pehli baar aata hai",
    "2 naye apps: Mobile Recharge Manager aur Expense Manager — dono offline HTML apps, phone me hi data save hota hai. Inka Home widget nahi hai, drawer me bhi nahi dikhte",
    "AI Auto Reply aur Progress waise hi hain — kuch hataaya nahi gaya"
)

private val WHAT_S_NEW_1_26_0 = listOf(
    "Favorites bar ab 10 slots ka hai: saat rang ki line par tap karte hi 2 rows (10 slots) khul jaati hain, dobara tap par wapas 1 row — pehle wale 5 favorites waise hi rehte hain",
    "Ek group me 4 apps, 10 groups tak — matlab favorites bar me zyada se zyada 40 apps",
    "Settings > Apps me har app ke ⋮ ya long-press se \"Add to Favorites\": Ai Chats ko Favorites me daalo to Home se ek tap me AI Chat khulta hai",
    "Settings > Widgets se \"Drawer Apps Entries\" wale options hata diye gaye — Launcher apps ab app drawer me nahi dikhte, isliye unke toggle ka koi matlab nahi tha; pehle se on ki hui entries bhi band ho jaati hain",
    "AI Auto Reply aur Progress waise hi hain — kuch hataaya nahi gaya"
)

private val WHAT_S_NEW_1_25_0 = listOf(
    "Focus — naya app: preset (15 / 25 / 45 / 60 min) ya apna preset, naye study task se, ya Study Manager ke kisi bhi task par timed focus session. Pause, resume, stop — minutes Study Manager aur Progress me judte hain",
    "Progress me Focus section: 7 din ke sessions, roz ke focus minutes, aur subject-wise breakdown",
    "AI Chat ab notes, quiz, flashcards aur test bhi banata hai — chat me widget card dikhta hai, tap karte hi apni screen khulti hai (quiz ek-ek sawaal, test timed + scored, flashcards palat kar)",
    "AI ab Study Popups, Checklist, AI Memory, notification texts aur focus sessions me bhi data save kar sakta hai — bina kisi nayi permission ke",
    "Notification Texts: har notification ka default text badlo aur alternate texts likho — wahi notification subah, dopahar, shaam aur raat me alag text ke saath aayega",
    "Auto-Reply Bot memory fix: har sawaal ab memory me log nahi hota (purani lines bahar nahi dhakelti), tumhari lines hamesha prompt me rehti hain, aur memory ki har line yahin se edit hoti hai",
    "Widgets sirf 11: Date, Time, Date Opens, Study Manager, Tasks, Alerts, Checklist, Goals, Banners, Countdowns, Progress — aur Apps tab me bhi sirf 11 apps, is order me: Study Manager, Study Popups, Goals, Alerts, Checklist, Countdowns, Banners, Progress, Ai Auto Reply, Ai Chats, Focus"
)

private val WHAT_S_NEW_1_24_0 = listOf(
    "Auto-Reply Bot ab Settings > Apps me hai — wo ek app hai, setting nahi",
    "Menu khatam: bot ab 1/2/3 menu nahi dikhata — seedha baat-cheet, memory se jawab",
    "Ek app, kai bots: Messages par Study Bot + doosra Auto Reply bot, WhatsApp par apna bot — har bot ka apna naam, contacts aur memory. Ek message ka jawab sirf ek bot dega",
    "Memory tumhare haath me: bot ki memory me kuch bhi add karo — bot har jawab me use yaad rakhega",
    "Messages double reply fix: ek hi SMS ka do baar jawab nahi aayega"
)

private val WHAT_S_NEW_1_23_2 = listOf(
    "Progress ab drawer app nahi hai — Settings > Apps me \"Progress\" se khulta hai, seedha 7-din Progress Bars",
    "WhatsApp bot ab alag hai: study menu sirf SMS (Pushpendra) ke liye, WhatsApp par sirf personal baat-cheet — kabhi menu nahi",
    "Bot ab menu repeat nahi karta: Notes ke baad wahi subject, sawaal ke baad wahi sawaal — aage ke liye 0 bhejne ki zaroorat nahi",
    "Lambe jawab ab alag-alag messages me aate hain — WhatsApp par ek bada bubble nahi, chhote hisse",
    "SMS par free text ab menu nahi dikhata — seedha sawaal ka jawab milta hai"
)

private val WHAT_S_NEW_1_23_1 = listOf(
    "Progress ab ek asli app hai: app drawer me \"Progress\" naam se, apne alag icon ke saath — seedha 7-din Progress Bars khulte hain",
    "Widgets settings ek hi jagah: purani Widgets settings me hi saare Home widget on/off aur launcher entries aa gaye — \"Home Widgets\" ka duplicate hata diya",
    "Messages app auto-reply fix: bot ab Reply button ko naam se dhoondhta hai — \"Mark as read\" ko skip karke, chahe wo pehla button ho ya wearable actions me ho. Google/Samsung Messages bhi cover hain"
)

private val WHAT_S_NEW_1_23_0 = listOf(
    "Auto-Reply Bot: SMS Study Bot (Pushpendra, RBSE Class 6) aur WhatsApp Personal Bot — alag on/off, trigger aur contacts",
    "Bhai se baat: menu me 5 dabate hi bot ruk jata hai, phone vibrate hota hai aur Home par banner lagta hai",
    "Widgets on/off: Progress, Banners, Countdowns, Tasks, Study, Alerts, Checklist, Popups, Goals — har widget alag se",
    "Har feature ka alag launcher entry: Progress, Banners, Countdowns, Tasks, Study, Alerts, Popups, Goals app drawer se seedha khulte hain"
)

private val WHAT_S_NEW_1_22_0 = listOf(
    "Progress Bars: \"Aaj ka Task\" widget ki jagah 7 din ki progress — aaj, pichhle 3 din aur agle 3 din — Tasks, Study Tasks, Alerts, Checklist aur Study Popups, har ek done/total ke saath. Din badalne ke liye swipe karo.",
    "Banners: ab Home par ek nahi, jitne chaho banners — swipe karke badlo. Banners screen se kisi bhi banner ko Home par lagao ya hatao.",
    "Countdowns bhi swipeable: Home par ek countdown per page, dots ke saath.",
    "AI Chat: ab kai chats — har chat ka apna naam, apna model aur apni history. Nayi chat banate waqt model set karo.",
    "File attach: chat me text/JSON file attach karo, AI use padhkar jawab dega.",
    "AI Memory: AI ko tumhare baare me kya yaad rahe — AI Settings se dekho, badlo ya hatao.",
    "AI ab aur bana sakta hai: countdown, banner, flashcards ke saath task, alert, study task aur goal bhi — sirf bol do. Aur jo data use nahi mila, wo khud maang leta hai; har chat me tay karo ki kaunsa data use khud se bheja jaye."
)
