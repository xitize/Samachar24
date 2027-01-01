# Samachar24 — Task & Roadmap Tracking

This document tracks completed architecture improvements, active tasks, and planned future enhancements for the Samachar24 Nepali News Aggregator app.

---

## Completed Improvements

- [x] **Hilt DI in WorkManager (`FeedSyncWorker`):** Annotated with `@HiltWorker` + `@AssistedInject` and configured `HiltWorkerFactory` in `SamacharApp`.
- [x] **Hilt DI in Home Screen Widget (`SamacharWidgetProvider`):** Integrated Hilt `@EntryPoint` with `EntryPointAccessors` to share singleton Room DB instance.
- [x] **Devanagari Clustering Threading:** Offloaded Devanagari text normalization, stemming, n-gram extraction, and similarity scoring to `Dispatchers.Default`.
- [x] **Room Offline Full-Text Caching:** Added `fullContent` column to `NewsItem` entity in Room DB (v3) and updated repository to save extracted text.
- [x] **Heuristic Readability Fallback Parser:** Implemented link-density scoring fallback for custom RSS feeds and unmapped news outlets.
- [x] **Detailed Lead Selection:** Weighted text length in `StoryClusterer.scoreLead` to prefer comprehensive news reports.
- [x] **Cross-Outlet Image Borrowing:** Automatically borrow valid thumbnail images from cluster members when the lead story lacks an image.
- [x] **Gradle Version Catalog Migration:** Created `gradle/libs.versions.toml` and cleaned up `app/build.gradle`.
- [x] **SQLite Parameter Safety:** Chunked `keepIds` in `NewsRepository.pruneOlderThan` to avoid SQLite's 999 bind parameter limit.
- [x] **Detail Reader Shimmer Loading:** Added `detail_shimmer_container` in `activity_detail.xml` and rich paragraph fallback formatting in `DetailFeed.kt`.
- [x] **Unit Test Suite Expansion:** Added unit test coverage for `MainVMTest` and `NewsRepositoryTest` using `kotlinx-coroutines-test` and `mockito-kotlin` (19 passing unit tests).
- [x] **Bookmarks in Room:** Saved articles have their own table (v4), a real migration, and survive cache clearing and pruning.
- [x] **Listen Playback:** Long articles are read in chunks, with working pause and resume from the mini player and lock screen.
- [x] **Nepali Interface:** All interface text is in resources, with a language choice in Settings.
- [x] **Release Build Checks:** CI shrinks the release code and verifies that the JSON models survive.

---

## Near-Term Enhancement Tasks

- [ ] **Reactive Preferences with Jetpack DataStore:** Replace `SharedPrefManager` with Jetpack DataStore to expose `Flow<AppSettings>` directly to `MainVM`.
- [ ] **Jetpack Glance Widget Migration:** Upgrade `SamacharWidgetProvider` from legacy `RemoteViews` to Jetpack Glance (`androidx.glance:glance-appwidget`) for type-safe responsive widget UI.
- [ ] **Readability4j Integration:** Integrate `readability4j` library for advanced DOM scoring on complex news websites.

---

## Long-Term Architectural Vision

- [ ] **Jetpack Compose UI Migration:** Migrate XML ViewBinding screens (`HomeFrag`, `DetailFeed`, `ProfileFrag`, `FeedAdapter`) to Jetpack Compose components.
- [ ] **Navigation 3 Migration:** Upgrade Navigation Component setup to Jetpack Navigation 3 for type-safe route handling.
- [ ] **Robolectric & Screenshot Testing:** Add Robolectric screenshot test coverage for `FeedAdapter` and `DetailFeed` layout rendering.
