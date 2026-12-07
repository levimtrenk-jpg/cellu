# Cellu STATUS (release stage: pre-release, private repo)
## Done (CI green: unit tests, assembleDebug, assembleRelease/R8)
Doctor, Guard, Coach, fonts, Hebrew wordmark, splash, unused apps, battery exemption, privacy/accessibility/licenses screens,
night saver, 80% alert (15 min worker), widget, quick tile, self-update (GitHub Releases + sha256 + FileProvider), release workflow (tag v*), docs site (docs/).
## v0.2.0 (2 Dec 2026)
In-app language switch (system/he/en), depth design (raised/sunk surfaces, tactile primary button, floating nav, softer green #3DB77C), +N gain chips, Fix all, sticky Home CTA.
Release flow: bump VERSION and push to main (tag pushes are blocked in the sandbox); release.yml signs with signing/cellu.jks.enc + KEYSTORE_PASSWORD secret.
Public repo: yes (made public 2 Dec). Pages: not enabled yet (needs browser, Settings > Pages > main /docs).
## v0.3.0
OLED pure-black option, "why this score" breakdown, vendor battery hints (Xiaomi/Samsung/Oppo/Huawei), undo all, animated score (respects animator scale 0).
Next ideas: before/after drain proof (needs data model), Sentry opt-in, Pages, skeleton states, font-scale/small-screen checks.
## v0.3.1 to 0.3.3
Background-app steps in the Fixes card; ring closes to full circle + pulse + dots at 100; background-app issue clears on return only when the app is restricted or force-stopped (AppOps run_any_in_background / FLAG_STOPPED; "Optimized" is not detectable); REMOVED the battery-optimization exemption request, permission and vendor hints (the app must not bypass what it teaches). Guard is WorkManager under normal Doze, so checks can be delayed.
## Not done
- Sentry opt-in (SDK not added; privacy text says off by default)
- Release signing key: needs KEYSTORE_B64 + KEYSTORE_PASSWORD secrets (Levi pastes)
- Repo must be public for downloads, self-update and GitHub Pages (Pages source: /docs on main)
- Never run on a real device: runtime, TalkBack, vendor background limits unverified
## Gotchas
- Cloud sandbox cannot reach Maven: build only via CI; track runs by head sha
- org.json needs a test dependency in unit tests

## v0.3.4 (2 Dec 2026)
- Bottom bar now has 4 tabs with outline icons: Home, Fixes, Progress, Settings. Settings is a tab (no top link, no back row); the bar hides only inside legal docs.
- Home: new Details card (app screen time 24h, power source when charging, voltage, estimated capacity, charge cycles on Android 14+). Items shown only when the device reports them.
- Deliberately not added: remaining battery time while discharging (no reliable Android API).
- Verified by CI compile only, not on a device.

## v0.3.5 (2 Dec 2026)
- New issue BATTERY_SAVER (+4): battery under 30%, not charging, saver off. Fix opens the saver settings (Android won't let apps enable it).
- New Suggestions section in Fixes (no score impact): refresh rate (screen supports 90Hz+) and dark mode off. Each opens display settings and can be hidden (Store tip_* flags).
- Auto-sync card was deliberately dropped (user's call).
- CI compile and unit tests only; not verified on a device.

## v0.3.6 (2 Dec 2026)
- Drain log: TickWorker now always runs (15 min) and records level/charging; kept 14 days in prefs ("log"). Drain.kt = pure maths (skips charging and gaps > 2h), unit-tested.
- Progress: "Today" line graph + unplugged drop, overnight line (00:00–07:00 window, -1h), Before/After card (needs 3 days each side of first fix, >=6 measured hours each).
- Heat alert moved from hourly GuardWorker to 15-min TickWorker with its own toggle (default on): once at >=42°, re-arms under 38°. (Lesson: guard already had heat; check existing features before proposing "new".)
- Home: shimmer skeleton while scanning (static if animations off), pull-to-refresh rescans.
- Crash reports: NOT added (user declined).
- CI compile + unit tests only.

## v0.4.0 (2.12.2026)
- זמן שנשאר / זמן עד מלא (Estimate.kt): מבית, ווידג'ט, אריח, ושורת סטטוס (מתג, כבוי כברירת מחדל, אייקון שמצויר ע"י StatusBar.kt; ספירה לאחור של המערכת בתוך ההתראה).
- התראות חדשות ב-TickWorker: מלא 100% (4), טעינה איטית (5), "לא תחזיק עד הערב" בבוקר (6), פריקה חריגה בלילה (7). מלא/איטי תחת מתג ההגנה על הטעינה; בוקר/לילה תחת Guard.
- ChargeStartWorker: עבודה חד-פעמית עם requiresCharging — מעדכנת את האייקון ברגע חיבור מטען, בלי polling.
- תיקונים: רשימת "בלי הגבלה ברקע" (isIgnoringBatteryOptimizations) עם כפתור לפרטי האפליקציה.
- מצב חירום בבית מתחת ל-15%.
- חוק סוללה ב-CLAUDE.md. לא נבדק על מכשיר: אייקון bitmap בשורת הסטטוס (יש יצרנים שמציגים רק אייקון סטטי), ושסלו < 1% בהגדרות > סוללה.

## v0.4.1–0.4.2 (2.12.2026)
- שורת סטטוס: "22%" בזמן מדידה, "6ש"/"40ד" אחר כך, הסבר בהתראה ובמתג.
- התראת ציון (8): נבדקת על ה-GuardWorker השעתי הקיים; מתחת ל-80 פעם אחת, חוזרת אחרי ≥85. לחיצה פותחת תיקונים (extra "tab").
- חיסכון אוטומטי ב-20% (מתג, כבוי): בהירות ידנית 25%, משוחזרת בחיבור מטען או מעל 25%. רק בהירות, כדי לא להתנגש עם חיסכון לילי (timeout).
- תזכורת טעינה 22:30 מתחת ל-40% (9), תחת מתג הטעינה.
- בית: "הכי בשימוש היום" (3 אפליקציות, 10+ דקות) עם כפתור הגבלה.
- Guard.notify פותח עכשיו את האפליקציה.
- לקח: אחרי push לוודא שה-run נוצר (פעם אחת GitHub לא הפעיל; workflow_dispatch פתר).

## v0.4.3
- הערכת זמן מיידית: זרם חי מהשבב (charge_counter/current_now) עד שיש מדידות; אחר כך שילוב 3 שעות אחרונות + ממוצע 14 יום; האחוז האחרון לא נספר.
- לבדוק על מכשיר: האם current_now סביר (יש יצרנים שמדווחים mA).

## v0.5.0 – בריאות הסוללה במרכז
- מסך הבית: כרטיס בריאות (חציון קיבולת 7 ימים / קיבולת מפעל מ-PowerProfile, נעלם אם אין 3 מדידות), כרטיס "יגיע ל-80%" בטעינה + התראה בזמן (Charge80Worker, עבודה אחת מושהית, בלי polling), הרגלי טעינה (7 ימים, 3 טעינות לפחות).
- חום: התראה קיימת ב-42° (לא שונתה). כפתור פותח הגדרות סוללה כלליות (אין deep link אחיד ל"הגנת סוללה").
- לא בוצע: קיפול "זמן/חשודים/חיסכון" לשורה אחת, נשאר כמו קודם.
- לבדוק במכשיר: האם designMah חוזר (reflection על PowerProfile), ושההתראה ב-80% מגיעה בזמן.

## v0.5.1
- הוסר "הרגלי טעינה" לבקשת לוי.

## v0.5.2
- טעינה: זמן עד מלא = נתון המערכת, אחרת זרם חי + האטה אחרי 80% (taperToFullMs), אחרת היסטוריה. ניסוח: "עד כיבוי" / "עד טעינה מלאה".
- לבדוק במכשיר מול זמן אמת.

## v0.5.3
- התראת הסטטוס: הוסרו המקרא (דוגמה "6ש" נראתה כנתון) והשעון שסופר שניות. כעת: "עד כיבוי: בערך X שעות ו-Y דק׳" + "28% · צריכה בערך Z% בשעה".

## v0.6.0 – דיוק הערכת הזמן
- כל דגימה שומרת גם את מונה הטעינה של השבב (µAh). הקצב נמדד ב-µAh (פי 1000 עדין מאחוזים שלמים): 3 שעות אחרונות 60% + 14 יום 40%, מתחיל אחרי חצי שעה ו-15 mAh. הזמן = מה שנשאר בפועל (כולל בריאות הסוללה) פחות 1% אחרון, חלקי הקצב.
- חלופות לפי הסדר: קצב באחוזים, אחר כך זרם חי.
- שעון הספירה לאחור הוחזר בהתראה (לבקשת לוי).
- לבדוק במכשיר: האם PROPERTY_CHARGE_COUNTER מדווח (בדגמים מסוימים לא).

## v0.6.1
- בבית: "אם תמשיך כמו עכשיו" (נשאר / ממוצע 4 קריאות זרם) + "צריכה אחרונה: X% בשעה". ההתראה נשארת על הצריכה הטיפוסית, כי בה המסך כבוי והזרם הרגעי נמוך מדי.
