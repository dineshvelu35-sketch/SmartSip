# SmartSip v1.0.0 – Implementation report (honest status)

## Build status
* **Compiled in CI** (GitHub Actions, JDK 17, Android SDK 34): `testDebugUnitTest`, `assembleDebug`, `bundleRelease` all succeed.
  Debug APK ≈ 19 MB. The build environment used to write the code had no Android SDK/Maven access, so *every* compile happened in CI.
* **Not yet done:** running the app on a real device or emulator, instrumentation/UI tests, manual theme/notification/TTS testing,
  tablet/low-end device testing. **No claim is made that the app has been functionally tested on a device.**
* The AAB is **unsigned**; sign it (or use Play App Signing) before upload. No PDF user guide, test-report PDF, feature graphic,
  screenshots or exported `.db` were produced.

## Actual content counts (all validated by `scripts/build_content.py`)
| Content | Delivered | Spec / agreed target |
|---|---:|---:|
| Categories | 30 (all required, each ≥1 question) | 30 |
| Daily/GK facts | 30 daily + 5 extra = 35 | 365 + 2,000 |
| Questions | 98 (62 MCQ, 10 True/False, 10 Rapid-fire, 16 flag Picture) | 1,000 agreed |
| Historical events | 24 | 100 agreed |
| Word of the Day | 20 | – |
| Mock tests | 20 × 10 questions | 20 agreed |

Content is **far below the targets**. It was kept small so that every item could be authored carefully and fully translated into all four languages
(100% of bundled items have Tamil, Telugu and Hindi). Because only 30 daily facts exist, the daily fact **cycles every 30 days** (deterministic, same fact all day).
Source references / verification dates are not populated per item yet. Use the importer to scale up.

## Translations
* All UI strings (286) and all content are machine-assisted in Tamil/Telugu/Hindi and flagged `machine_assisted_unverified`.
* **Native-speaker review is required before public release.** Editable CSVs: `docs/translation_review_ui.csv`, `docs/translation_review_content.csv`.
* Language switching is instant (no restart); notification and widget follow the selected language.

## Implemented
Offline Room DB seeded from JSON; onboarding + language selection; Home dashboard; Explore/categories/category detail; 12 quiz modes
(Daily, Quick, Topic, Rapid Fire, True/False, Picture, Survival, Mixed, Mock Test, Practice, Two-Player, Weekly); result screen;
XP/levels/15 achievements; streaks; mistakes + spaced-repetition scheduling (stage tracking simplified); bookmarks; flashcards;
knowledge calendar + On This Day; Word of the Day; offline multilingual search with history; analytics from real stored data;
7 AM notification (exact alarm when allowed, inexact fallback, reboot/time-zone/time-change rescheduling, once-per-day guard, test notification);
Glance home-screen widget; TTS helper; Light/Dark/System theme fully app-controlled (no dynamic colour, `forceDarkAllowed=false`);
font size and reading speed; backup/restore (validated, transactional); JSON content-pack importer; reset progress; unit tests (8).

## Known gaps / not implemented (be aware)
* Not built as separate features: Daily Brain Workout, Fact or Myth screen, One-Minute Learning, Knowledge Passport screen (stamps are stored but not shown),
  Smart Share image cards (only plain-text share of the app), Quiz/Weekly reminder notifications, answer-review screen, difficulty selection screen,
  per-category completion progress, Personal-Best "best accuracy/longest streak" display, display-name editing, reduce-animations toggle.
* Quiz play: no countdown timer for Rapid Fire, no pause/resume or unfinished-session resume UI, no skip button, no sound/vibration effects yet
  (settings exist but are not yet wired to the quiz screen), no confetti.
* Mock tests are the generated 20×10 sets (not 25/50/100-question exams). Picture quiz uses flag emoji, not bundled images.
* Bilingual toggle is stored but not yet applied on every screen. "Rate app" and "Help" entries are not included.
* Accessibility (TalkBack descriptions, 48dp audit) and performance profiling have not been audited. Weekly-challenge reward XP and 7-day streak XP are not awarded.
* Manifest declares `SCHEDULE_EXACT_ALARM`; keep the Play Console declaration honest (inexact fallback exists). `USE_EXACT_ALARM` was removed to avoid policy issues.
* Package name / app-name availability on Google Play has not been verified. Privacy policy needs a contact e-mail before submission.

## Theme (spec §17)
`isSystemInDarkTheme()` is called only inside `SmartSipTheme` and only when SYSTEM is selected; default is LIGHT. The six system×app theme combinations
have **not** been manually tested on a device.
