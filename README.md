# SmartSip – Daily GK & Quiz

*A Sip of Knowledge Every Morning.*

Native Android app (Kotlin, Jetpack Compose, Material 3, Room, DataStore, MVVM) for offline general-knowledge facts and quizzes in **English, Tamil, Telugu and Hindi**. No login, no ads, no analytics, no internet permission.

* applicationId `com.smartsip.dailygk` · versionName 1.0.0 · versionCode 1 · minSdk 26 · targetSdk 34

## Get the app
CI builds on every push to `main`. The latest installable debug APK is attached to the
[`debug-latest` release](../../releases/tag/debug-latest). The unsigned release bundle (AAB) is a workflow artifact.

## Build locally
See [docs/BUILD_INSTRUCTIONS.md](docs/BUILD_INSTRUCTIONS.md). Short version: JDK 17 + Android SDK 34, then `./gradlew assembleDebug`.

## Status and honesty notes
Read [docs/IMPLEMENTATION_REPORT.md](docs/IMPLEMENTATION_REPORT.md) – it lists exactly what is implemented, actual content counts,
what has and has not been tested, and what is still missing. Tamil/Telugu/Hindi text is **machine-assisted and must be reviewed by
native speakers before a public Play Store release** (editable CSVs in `docs/`).

## Repo map
* `app/src/main/kotlin/...` – app code (`ui/`, `domain/`, `data/`, `notifications/`, `widget/`)
* `app/src/main/assets/content/` – bundled content packs (flat JSON arrays)
* `content_src/` + `scripts/build_content.py` – content authoring sources, merge + validation (duplicates, answer keys, translations)
* `scripts/gen_ui_strings.py` – generates `values-ta/te/hi/strings.xml` and `docs/translation_review_ui.csv`
* `scripts/export_translation_csv.py` – exports all content in 4 languages for review

## Content packs (expanding to 10,000+ questions)
Settings → *Import content pack* accepts a JSON array of facts, questions, historical events, word-of-day, categories or mock tests
(same schema as the bundled files). Packs are validated, merged by ID, and never touch user progress.
