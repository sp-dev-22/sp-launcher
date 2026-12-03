# SP Launcher — Future Updates List

Ye list aane wale updates ke liye hai. Jo kaam abhi nahi karna, wo yahan likha rahega taaki bhoole nahi.

## 1. Smart App Suggestion (naya feature — abhi banana nahi hai, sirf list me add kiya hai)

Added: 2026-12-02, user ke request par. Status: **Done — built in v1.27.0 (2026-12-03). REMOVED in v1.29.0 (2026-12-03) at the user's request — not useful, spoiled the Home look. 3rd row, red line, UsageStats permission and Settings toggle all deleted; Favorites back to 2 rows / 10 slots. (Ye spec sirf history ke liye rakha hai.)** Auto scores offline launch history recorded only from launches through this launcher (no UsageStats, no new permission); Manual windows take precedence when they cover now, Auto fills the row otherwise; hidden apps never in Favorite/Group pickers, frozen in Suggestions with vault PIN or fingerprint (framework BiometricPrompt, no new dependency), opens once only, never unhidden. **Update v1.28.0 (2026-12-03):** Auto ab real UsageStats se score karta hai — `PACKAGE_USAGE_STATS` permission + Usage Access system screen, on/off toggle, permission na ho to prompt card (khaali/wrong suggestions nahi); launcher se khole gaye apps ki history ab score nahi karti.

### 1. Favorites Bar ka structure — 3rd Row (Suggestion ke liye)
- Favorites Bar me ab 2 rows hain (v1.26.0). Isme ek **3rd Row** chahiye, jo **sirf Suggestion ke liye** hogi.
- 3rd Row me **5 slots** honge.
- Is Row ke upar chhota sa likha hoga: **"SUGGESTED FOR YOU"**.
- **1st aur 2nd Row ka samaan kabhi hilna nahi chahiye, wo pakka rahega.** Suggestion Row unhe touch nahi karegi — sirf 3rd Row badalti rahegi.

### 2. Suggestion kaise kaam karega — 2 tarike
**A) Auto Time Duration > Suggestion (default ON)**
- Launcher **offline hi** user ke use ko dekhega.
- Jaise user roz subah 7 baje BSTC kholta hai, to subah 7 baje BSTC suggest karega. Roz raat 10 baje YouTube kholta hai, to raat 10 baje YouTube suggest karega.
- Isme **Time + Kitni baar khola, dono ka mix** use karna hai.
- Ye **bilkul offline** hona chahiye — user ka data phone se bahar nahi jana chahiye.

**B) Manual Time Duration > Suggestion**
- User khud **Settings** me jaake time set kar sake.
- Jaise: Subah 7–9 — BSTC, Testbook; Dopahar 2–4 — Amazon, Vi, PhonePe.
- Pehle **Auto ON** rahe, agar user chahe to Manual me apna time set kar de.

### 3. Hidden Apps ka rule — sabse zaroori
- **Favorite Apps ki List me Hidden Apps — NAHI dikhane hain.**
- **Favorite Groups ki List me Hidden Apps — NAHI dikhane hain.**
- **Lekin Suggestion me Hidden Apps — DIKHANE hain, lekin Freeze karke.**
- Matlab Suggestion me Hidden App ka icon dikhega lekin **Fake Name** se, jaise **"Hidden"**, aur icon **thoda blur** hoga.
- Us par Tap karne par ek **Input Box** khulega, jisme **Password daalna hoga ya Fingerprint** use karna hoga.
- Password (Hidden Apps wala) sahi hone par App **sirf One Time ke liye** khulega.
- App se bahar aate hi wo **wapas Hidden** ho jayega. Agli baar fir Password mangega.

### 4. Design
- Favorites Bar ke neeche ek patli Rainbow Line hai, jisko click karne par Favorites Bar khulta hai.
- Suggestion wali 3rd Row ke upar Rainbow Line jaisi hi ek **patli line** ho, lekin uska color **Lal (Red)** ho, taaki pata chale ye alag hai.

## 2. What's New — Settings me button

Added: 2026-12-02, user ke request par. Status: **Done — built in v1.27.0 (2026-12-03).** Settings > "What's New" reopens the same popup; dismissing that reopen records no version state.

- **Settings me ek button** ho (naam: "What's New").
- Us button ko dabane par **wahi popup khule jo app ko update karke pehli baar kholne par aata hai** — matlab current version ka What's New dialog, usi content ke saath.
- Popup ko dobara kholna sirf dikhane ke liye hai — version ya dikhaya-gaya status change nahi hona chahiye.

## 3. New Launcher Apps (without home screen widget)

Added: 2026-12-03, user ke request par. Status: **Done — built in v1.27.0 (2026-12-03).** Both HTML files bundled as assets (`app/src/main/assets/webapps/recharge_manager.html`, `expense_tracker.html`, byte-identical to the sources), opened in an in-app WebView with JavaScript + DOM storage and base URL `https://sp-launcher.local/` so localStorage works; 13 Launcher apps now, no Home widget toggle and no drawer entry for either. **Update v1.28.0 (2026-12-03):** WebView hata diya — dono apps ab native Kotlin + Compose hain, saare features replicate kiye gaye, purana localStorage data pehli baar hidden WebView se ek baar migrate hota hai; HTML assets delete kar diye gaye.

- **(1) Mobile Recharge Manager** — source file: `workspace/user/files/Family_Recharge_Manager.html` (Family Recharge Manager, offline, localStorage).
- **(2) Expense Manager** ("Expanse Manager") — source file: `workspace/user/files/Expense_Tracker.html` (Expense Tracker — Pocket Money, offline, localStorage).
- Dono **Launcher Apps** banenge — Settings > Apps tab me dikhenge, Favorites me Add kiye ja sakenge (v1.26.0 wala Add to Favorites system).
- **Home screen widget NAHI banana hai** in dono ka — Widgets list me inke toggle nahi aane chahiye.
- Dono HTML files offline hain (koi CDN / internet nahi), isliye in-app WebView me localStorage ke saath chalane hain.

## 4. Auto-Reply Bot — Smart Memory + Home Banner (proposed, NOT built)

Added: 2026-12-03, user ke sawaal par ("bot memory me kuch save nahi karta, na hi jaruri cheezon ka Home banner banata hai"). Status: **Done — built in v1.29.0 (2026-12-03).** v1.28.1 phone test PASS ho gaya (user ne 2026-12-03 16:12 IST confirm kiya "naya version fully working hai"). Banners feature hata diya gaya aur Countdowns Alerts me merge ho gaye — isliye is item ka "Banner" hissa "Alert" bana: Save / Save + Alert / Ignore. Neeche section 5 me v1.29.0 ka poora plan hai.

### Aaj ki haalat (v1.28 source se verified)
- Bot ki memory manual hai: `BotEngine.memorySummary` me user ki lines (newest 15, hamesha prompt me) + bot ki notes (newest 5) jati hain. v1.25.0 fix ke baad **kuch bhi auto-save nahi hota** — pehle har sawaal "X ne sawaal poochha" banke memory bhar deta tha aur 200-line cap se user ki lines bahar ho jati thi, isliye auto-logging band ki gayi thi.
- Banner banane ka rasta maujood hai (`LauncherPreferences.addBanner`, AI Chat use karta hai), lekin `BotEngine` use kabhi call nahi karta — isliye bot se banner banta hi nahi.
- Isliye seedha auto-save wapas laana galat hoga — wahi kachra wapas aa jayega. Solution: **smart-save, approval ke saath.**

### Design — ek tap me Save / Save + Banner / Ignore
1. **Pehchan (offline, pehle version me Gemini nahi):** incoming SMS/WhatsApp me ye mile to candidate banao — "yaad rakhna / yaad rakh / note kar lo", ya date/time wale shabd "kal / aaj / 10 baje / test / exam / fees / recharge". Aam baat-cheet ("kya haal hai", sawaal-jawab) par kuch nahi.
2. **Pending list, seedha save nahi:** candidate `AutoReplyBotScreen` me "Pending" me dikhe — kis message se aaya, suggested memory line kya hai, suggested banner title kya hai (jaise "Kal Hindi Test"). User ek tap me chune: **Save** / **Save + Banner** / **Ignore**. Bina approval ke memory ya banner me kuch nahi jayega.
3. **Save karne par:** `addBotMemory` se `addedByUser=false` line bane, usi contact ke phone par (bot-level nahi, taaki Study Bot ki baat personal bot me na ghuse). Ye 5 auto-note slots me gini jayegi — user ki 15 lines kabhi bahar nahi hongi. Duplicate line (pehle se memory me hai) dobara pending nahi banegi. Pending max 3 per bot, 7 din me expire.
4. **Banner karne par:** maujooda `addBanner(makeActive=true)` hi use ho — title chhota ("Kal Hindi Test"), body me detail, `createdByAi=true`. Banner tab tak Home par rahe jab tak user hataye na (maujooda undo wala rule). Ek waqt me ek bot ka max 1 pending banner.
5. **Per-bot toggle:** har bot ki screen me "Important cheez suggest karo" switch — Study Bot par default ON, user chahe to kisi bot par OFF kar de.
6. **No new permission, no new data:** pending list phone par hi, koi naya API call nahi (pehchan offline keywords se), purani memory untouched, koi migration nahi.

### Out of scope (is version me nahi) — UPDATE 2026-12-03 16:12: ye line ab galat hai, user ne Banners hata ke Alerts use karne ko kaha hai, aur Countdowns bhi Alerts me merge karne ko kaha hai. Isliye is version me sirf Memory + Alert, Banner/Countdown alag se nahi.
- Bina puche auto-save ya auto-banner — kabhi nahi.
- Naya app — UPDATE: QR Scanner naya app jud raha hai (section 5 dekho), drawer change, widget change — kuch nahi.

### Phone-test checklist (v1.24.0 wali tarah) — UPDATE 2026-12-03 16:12: Pushpendra ab AI Auto Reply use nahi kar raha, user ne use launcher se hataane ko kaha hai. Isliye test 1 ka example ab Pushpendra se nahi, user ke apne personal bot se hoga. Pushpendra wali line ("Pushpendra ko Hindi me Sangya padhni hai") bhi uske saath hat jayegi.
1. Pushpendra se SMS: "kal Hindi ka test hai" → Pending dikhe, approve karne par agli reply me wo baat use ho, Home par banner aaye.
2. "kya haal hai" jaise message par koi Pending na bane.
3. Ignore karne par memory aur banner — dono me kuch na jaye.
4. User ki purani line ("Pushpendra ko Hindi me Sangya padhni hai") 20 auto-lines ke baad bhi prompt me rahe.

## 5. v1.29.0 Cleanup (requested 2026-12-03 16:12 IST, confirmed 16:22 IST, BUILT 2026-12-03)

User ne kaha: "ho gayi na safai!" — update se pehle batana hai kuch aur migrate/merge karna hai kya. User ne 16:22 IST confirm kiya: Pushpendra app AUR notes dono se hatao; ek hi unified Auto Reply bot (WhatsApp + Messages); Alerts hi use honge, banner naam ka feature kahin nahi hoga; Study Popups alag, Recharge/Expense alag — aur koi merge nahi. **Built as v1.29.0 (versionCode 46).**

1. **Auto Reply Bot fix (item 4, Alert wala roop):** smart-save important info to memory + notify via Alert (Banner nahi — Banners feature hat raha hai, dekho point 5).
2. **QR Scanner — naya Launcher app:** camera se QR scan, text/link dikhaye, copy/open kare. Final apps 12 honge.
3. **Smart App Suggestion — poora remove:** 3rd row, red line, UsageStats (`PACKAGE_USAGE_STATS`) permission, Settings toggle. Favorites wapas 2 rows / 10 slots.
4. **Pushpendra — Launcher aur notes dono se remove (user ne 16:22 IST confirm kiya):** uska Study Bot, uski memory, uska contact whitelist se hatenge; person note bhi delete ho gaya. Ek hi unified Auto Reply bot bacha hai (WhatsApp + Messages dono par).
5. **Banners feature — poora remove, Alerts use karo:** Banners app, widget toggle, Home banner display hatenge. AI Chats + AI Auto Reply ko Alert banane ki power milegi. Backup ke banners naye version me khud Alerts me migrate ho jayenge.
6. **Countdowns — Alerts me merge:** Countdowns app hatega. Countdowns Alerts me migrate honge, target date ke saath — Alert me dikhega "X din bache hain". AI ab Countdown nahi, Alert banayega.

**Final apps (12):** Study Manager, Study Popups, Goals, Alerts, Checklist, Progress, Ai Auto Reply, Ai Chats, Focus, Mobile Recharge Manager, Expense Manager, QR Scanner.

**Final (user ne 16:22 IST confirm kiya):** Alert hi hoga (banner nahi). Koi aur merge nahi: Study Popups alag, Recharge + Expense alag, Study Tasks alag, Focus alag; Goals/Progress alag, AI Chats/Auto Reply alag (sirf Alert power mili), Notification Texts alag.
- Backup: install se pehle `sp-launcher-backup.json` lena hai (throwaway signing — backup-uninstall-install-restore).
