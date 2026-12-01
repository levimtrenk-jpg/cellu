# Cellu: STATUS
Stage: pre-release, nothing published. Distribution: signed APK via GitHub Releases (no store). Repo: private, levimtrenk-jpg/cellu.
Brand: Prompt Blue #0B132B, AI Green #39FF88, mark = open "c" with battery terminal.
Build: only GitHub Actions can build (Google Maven blocked in the cloud session and VM). CI runs unit tests + debug APK. Last run green.

Done (CI-verified to compile and pass 6 unit tests, NOT run on a device yet):
- Scanner: battery level/temp/charging/health, usage events (foreground + foreground-service time, 24h), connections (NFC, Bluetooth, location), screen timeout, brightness.
- Score engine (pure, tested): 100 minus capped penalties (apps 30, screen 25, heat 20, connections 15, health 10).
- Fixes: direct (screen timeout 30s, auto brightness, with Undo, needs Write Settings permission), or opens the right system screen (NFC, Bluetooth, location, app info). Rescans on resume; "fixed" only when the issue really disappeared.
- Guard: hourly WorkManager check, heat and fast-drain notifications with 3h cooldown.
- Coach: daily score history, streak, weekly bars, capacity estimate (labeled estimate).
- Settings: guard toggle, privacy text, delete all data. Hebrew + English, haptics on every tap.

Not done: Rubik/Assistant fonts bundled, 80% charge alert, per-app language switch (follows system), profiles, widget, quick tile, unused-apps finder, "what changed after install", self-update, signing + Releases, download page, Sentry, privacy policy page, accessibility statement, licenses screen, launch animation, Hebrew outlined wordmark.
Known limits: guard may be paused by Samsung/Xiaomi battery managers (needs battery-optimization exemption flow). History kept in SharedPreferences, not Room.
Open: Google developer registration for sideloaded apps (2027+), what Israel requires. Name availability (Play, domains) unchecked. GitHub username is visible on a public download page.
