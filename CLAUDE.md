# PFM

- Every change a user would notice needs a note in `release-notes/` (a new file, English and Italian): the app shows it when it offers the update. See `release-notes/README.md`.
- UI text goes in both `res/values` and `res/values-it`; keep `docs/TUTORIAL.md` and `docs/TUTORIAL.it.md` in step.
- The in-app updater depends on the releases CI publishes: tags `v0.<minor>.<run number>`, not draft or prerelease, with the APK attached.
