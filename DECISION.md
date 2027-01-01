# Architectural Decision Records (ADRs) for Samachar24

This document records key technical and architectural decisions made during the development and refactoring of the Samachar24 Nepali News Aggregator app.

---

## ADR 001: Hilt Integration in WorkManager and Home Screen Widget

### Context
`FeedSyncWorker` and `SamacharWidgetProvider` previously constructed `Room.databaseBuilder(...)` and `OkHttpClient` instances manually inside execution calls (`doWork()` and `onUpdate()`). This bypassed dependency injection, created duplicate database connections on disk, and duplicated database configuration logic (`fallbackToDestructiveMigration`).

### Decision
1. Refactored `FeedSyncWorker` to use `@HiltWorker` + `@AssistedInject`, directly injecting `NewsRepository` and `NewsDao`. Configured `HiltWorkerFactory` via `Configuration.Provider` in `SamacharApp`.
2. Refactored `SamacharWidgetProvider` to use a Hilt `@EntryPoint` (`WidgetEntryPoint`) with `EntryPointAccessors.fromApplication(...)` to obtain `NewsDao` from Hilt's singleton Room database instance.

### Status
Accepted & Implemented.

---

## ADR 002: Offloading Devanagari Story Clustering to `Dispatchers.Default`

### Context
`StoryClusterer.cluster(...)` performs CPU-intensive Devanagari string operations for up to 250 items: text normalization (Devanagari sibilants, hraswa/dirgha variants), suffix stemming, 4-gram extraction, and pairwise Jaccard similarity scoring. Previously, clustering executed synchronously inside `combine` on the collecting dispatcher, creating potential UI frame drops.

### Decision
Shifted all calls to `StoryClusterer.cluster(...)` inside `MainVM` and `NewsRepository` to `kotlinx.coroutines.withContext(Dispatchers.Default)`.

### Status
Accepted & Implemented.

---

## ADR 003: Room Schema Migration & Offline Full-Text Article Caching

### Context
`DetailFeed` fetched full article text over the network on demand using Jsoup. If a user opened an article while offline, only a short RSS summary was displayed.

### Decision
1. Added a `fullContent: String? = null` column to the `NewsItem` entity in Room DB.
2. Bumped `NewsDb` schema version from 2 to 3.
3. Added `updateFullContent(id, text)` query in `NewsDao`.
4. Updated `fetchFullArticleText` in `NewsRepository` to check Room cache first and save extracted text to Room DB upon successful fetch.

### Status
Accepted & Implemented.

---

## ADR 004: Universal Full-Text Reader Extraction with Heuristic Readability Fallback

### Context
`NewsRepository.fetchFullArticleText` relied on site-specific CSS selectors for 11 top Nepali news portals. For unlisted outlets or custom user RSS feeds, selector mismatches could return empty text.

### Decision
Added a heuristic readability fallback algorithm: when site-specific selectors fail or yield no `<p>` tags, the extractor evaluates candidate block elements (`div`, `section`, `article`), scoring blocks by text length and link-density ratios (`linkLength / textLength < 0.4`), ensuring clean text extraction across any RSS source.

### Status
Accepted & Implemented.

---

## ADR 005: Detailed Story Lead Selection & Cross-Outlet Image Borrowing

### Context
Story clusters previously picked leads primarily by source priority and thumbnail presence, occasionally choosing short summary items over comprehensive full-length news reports. Additionally, if the winning detailed lead lacked a thumbnail image, the cluster card appeared image-less.

### Decision
1. Updated `scoreLead(...)` in `StoryClusterer` to heavily weight content text length (`fullContent` > `content` > `description`).
2. Updated `cluster(...)` so that if the winning detailed lead story has no image, it searches other outlets covering the same story in the cluster and borrows a valid image URL for the lead card.

### Status
Accepted & Implemented.

---

## ADR 006: Gradle Version Catalog Migration (`gradle/libs.versions.toml`)

### Context
Dependencies and library version strings were hardcoded directly across `app/build.gradle`.

### Decision
Created `gradle/libs.versions.toml` defining centralized version aliases for AndroidX, Hilt, Room, WorkManager, OkHttp, Retrofit, Glide, Jsoup, RSS Parser, and testing libraries. Cleaned up `app/build.gradle` and removed unnecessary `multiDexEnabled true` (unneeded for `minSdk 24`).

### Status
Accepted & Implemented.

---

## ADR 007: Detail Screen Shimmer Loading & Paragraph-Formatted Context Fallback

### Context
While full article text was being loaded in `DetailFeed`, the screen used a simple opacity pulse on existing summary text. If extraction failed, raw RSS HTML text could appear without proper paragraph formatting.

### Decision
1. Added `detail_shimmer_container` with placeholder shimmer bars in `activity_detail.xml`.
2. Implemented `buildRichFallbackText(...)` in `DetailFeed.kt` to format RSS content/description into structured paragraphs.
3. Displayed shimmer placeholder during network fetch and seamlessly updated the UI with full text without text loss on failure.

### Status
Accepted & Implemented.

---

## ADR 008: Reactive StateFlow Evaluation for Empty Database & Refreshing States

### Context
`MainVM.news` StateFlow combine block previously did not observe `_isRefreshing` or `_hasLoadedOnce`. On app launch, when Room emitted an initial empty list (`[]`), `news` immediately transitioned to `UiState.Success(emptyList())` before the initial RSS feed refresh completed, causing `HomeFrag` to flash the "No articles available" / "No matching articles" empty state card before the news list was populated.

### Decision
1. Included `_isRefreshing` in `MainVM.news` Flow `combine`.
2. Ensured that if the local database is empty while `_isRefreshing` is true or initial load has not completed, `news` emits `UiState.Loading`.
3. Added unit test `newsFlowEmitsLoadingWhenDbIsEmptyAndRefreshing` in `MainVMTest.kt`.

### Status
Accepted & Implemented.

---

## ADR 009: Bookmarks in Room

### Context
Bookmark IDs lived in SharedPreferences while the articles lived in Room. Clearing the cache, a destructive schema change, or the 250-item feed limit could each make a saved article disappear.

### Decision
1. Added a `bookmarks` table (schema v4). Cleanup queries exclude bookmarked articles, and the Saved screen has its own query.
2. Bookmark IDs from older versions are imported once by `NewsRepository`, before any cleanup runs.
3. Destructive migration is now limited to schemas 1 and 2. Later versions need a real migration.

### Status
Accepted & Implemented.
