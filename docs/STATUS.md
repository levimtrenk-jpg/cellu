# Cellu STATUS (release stage: pre-release, private repo)
## Done (CI green: unit tests, assembleDebug, assembleRelease/R8)
Doctor, Guard, Coach, fonts, Hebrew wordmark, splash, unused apps, battery exemption, privacy/accessibility/licenses screens,
night saver, 80% alert (15 min worker), widget, quick tile, self-update (GitHub Releases + sha256 + FileProvider), release workflow (tag v*), docs site (docs/).
## Not done
- Sentry opt-in (SDK not added; privacy text says off by default)
- Release signing key: needs KEYSTORE_B64 + KEYSTORE_PASSWORD secrets (Levi pastes)
- Repo must be public for downloads, self-update and GitHub Pages (Pages source: /docs on main)
- Never run on a real device: runtime, TalkBack, vendor background limits unverified
## Gotchas
- Cloud sandbox cannot reach Maven: build only via CI; track runs by head sha
- org.json needs a test dependency in unit tests
