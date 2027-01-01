# Repository Guidelines for Samachar24

Samachar24 is a modern, ad-free Nepali news aggregator built for Android using Material 3, Hilt DI, Room DB, WorkManager, and Devanagari story clustering.

---

## Project Structure & Architecture

The project is structured as a single Android app module (`:app`).

- **Application & DI (`com.kshitiz.samachar24`):** `SamacharApp` manages global theme, dynamic color, `HiltWorkerFactory` setup, and background sync scheduling. Hilt modules reside in `di/` (`DatabaseModule`, `NetworkModule`).
- **Data Layer (`data/`):**
  - `local/entity/NewsItem.kt`: Room entity indexed by `publishedAt` with JSON `RssItemConverter` and offline `fullContent` caching.
  - `local/entity/Bookmark.kt`: Saved articles. Cleanup queries must never delete bookmarked rows. Every schema change needs a migration in `NewsDb` (schemas are exported to `app/schemas/`).
  - `local/dao/NewsDao.kt`: Data access object providing Flow streams, bookmarks, full-text caching updates, and pruning queries.
  - `repository/NewsRepository.kt`: Single source of truth. Handles RSS feed fetching via OkHttp + RSS Parser, source health tracking, Jsoup site-specific & heuristic readability extraction, and SQLite safety.
  - `repository/DateRepository.kt` & `ArticleDates.kt`: Find dates for outlets whose feeds have none, from the article address or page. Their articles are stored only once dated, so check these patterns if such an outlet goes quiet.
- **Story Clustering (`ui/model/StoryCluster.kt`):** `StoryClusterer` groups articles across 30+ outlets using Devanagari spelling normalization, suffix stemming, 4-gram overlap, text-length lead scoring, and cross-outlet thumbnail image sharing.
- **UI & ViewModels (`ui/`):**
  - `viewmodel/MainVM.kt`: Exposes reactive `UiState` via `StateFlow` and computes filtered story clusters on `Dispatchers.Default`.
  - `screen/HomeFrag.kt` & `ProfileFrag.kt`: Home feed fragment (chips, shimmer, pull-to-refresh) and Settings fragment (theme, font, source toggles, custom RSS manager).
  - `screen/DetailFeed.kt`: Full article reader with shimmer loading, TTS speech engine, bookmarks, and "Also covered by" bottom sheet.
- **Background Sync & Widgets:**
  - `worker/FeedSyncWorker.kt`: `@HiltWorker` executing periodic background feed syncs and multi-outlet breaking news alerts.
  - `widget/SamacharWidgetProvider.kt`: Home screen widget updating top headlines via Hilt `EntryPointAccessors`.

---

## Build, Test, and Development Commands

All dependencies are defined in `gradle/libs.versions.toml`.

```bash
# Assemble Debug APK
./gradlew assembleDebug

# Assemble Release APK
./gradlew assembleRelease

# Run all unit tests
./gradlew testDebugUnitTest

# Run a single unit test class
./gradlew testDebugUnitTest --tests "com.kshitiz.samachar24.MainVMTest"

# Run a single specific test method
./gradlew testDebugUnitTest --tests "com.kshitiz.samachar24.StoryClustererTest.prefersArticleWithLongerContentAsLead"
```

---

## Play Store Releases

`fastlane/` uploads releases and the store listing; `docs/play-store.md` explains how. Raise `versionCode` and add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` for every upload. Never commit the Google Play key.

---

## Coding Style & Guidelines

1. **Language & Target:** Kotlin targeting `compileSdk 37`, `targetSdk 36`, `minSdk 24`, Java 21 compatibility.
2. **Dependency Injection:** Use Hilt annotations (`@AndroidEntryPoint`, `@HiltViewModel`, `@HiltWorker`, `@Inject`). For broadcast receivers like `AppWidgetProvider`, retrieve dependencies using `@EntryPoint` and `EntryPointAccessors.fromApplication(...)`.
3. **Threading & Coroutines:**
   - Use `Dispatchers.IO` for network calls, Room DB operations, and Jsoup HTML parsing.
   - Use `Dispatchers.Default` for CPU-bound computations (Devanagari text normalization, stemming, n-gram extraction, and story clustering).
   - Avoid executing heavy computations directly inside main-thread UI callbacks or Flow collectors.
4. **SQLite Safety:** Always chunk large list parameters passed to Room SQL `IN` queries (e.g. `ids.chunked(800)`) to avoid SQLite bind variable limits (999).
5. **Text:** Put all interface text in `res/values/strings.xml` and `res/values-ne/strings.xml`. Outside activities and fragments, use `context.localized(...)` so it follows the in-app language.
6. **JSON Models:** Classes that Gson reads by field name need a keep rule in `proguard-rules.pro` and an entry in `scripts/check-release-models.sh`.
7. **Fonts:** To keep the app small, `newspaper_masthead.ttf` only has Latin letters, digits and the letters of the `app_name` and `nav_*` texts, and `noto_serif_devanagari.ttf` only weights 400 to 700, without the width axis. Keep the bold weight: newer Android versions use it for headlines. If a screen title needs other Nepali letters, subset the original Rozha One font again.

---

## Testing Guidelines

- Unit tests reside in `app/src/test/java/com/kshitiz.samachar24/`.
- Frameworks: JUnit 4, `kotlinx-coroutines-test`, `mockito-kotlin`.
- Coroutine Testing: Use `UnconfinedTestDispatcher()` and `Dispatchers.setMain(...)` in `@Before` / `@After` blocks when testing `StateFlow` emissions or ViewModels.
