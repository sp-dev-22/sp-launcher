# SP Launcher — Future Updates List

Ye list aane wale updates ke liye hai. Jo kaam abhi nahi karna, wo yahan likha rahega taaki bhoole nahi.

## 1. Smart App Suggestion (naya feature — abhi banana nahi hai, sirf list me add kiya hai)

Added: 2026-12-02, user ke request par. Status: **Done — built in v1.27.0 (2026-12-03).** Auto scores offline launch history recorded only from launches through this launcher (no UsageStats, no new permission); Manual windows take precedence when they cover now, Auto fills the row otherwise; hidden apps never in Favorite/Group pickers, frozen in Suggestions with vault PIN or fingerprint (framework BiometricPrompt, no new dependency), opens once only, never unhidden. **Update v1.28.0 (2026-12-03):** Auto ab real UsageStats se score karta hai — `PACKAGE_USAGE_STATS` permission + Usage Access system screen, on/off toggle, permission na ho to prompt card (khaali/wrong suggestions nahi); launcher se khole gaye apps ki history ab score nahi karti.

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
