# Samachar24

A modern, fast, ad-free **Nepali News Aggregator** for Android built with Material 3, Dynamic Color, Room, Hilt, and WorkManager.

## Features
- **31 Live-Verified Nepali News Sources** across National, English, Business, Sports, and Tech (Online Khabar, Setopati, Ratopati, BBC Nepali, Gorkhapatra, Naya Patrika, Annapurna Post, Nagarik News, Baahrakhari, Nepal Khabar, Desh Sanchar, The Rising Nepal, Clickmandu, HamroKhelkud, Techmandu, and more).
- **Devanagari-Aware Story Clustering:** Automatically groups the same news story across outlets using Nepali spelling normalization, suffix stemming, and n-gram overlap — with **`+N more sources ›`** pills, a comparison Bottom Sheet, and an **"Also covered by"** section inside every article.
- **Auto-Loading Reader View:** Uses site-specific `jsoup` parsers for Nepal's top 11 news outlets to display clean full-article text directly on open, with Chrome Custom Tabs fallback.
- **4-Tab Icon-Only Bottom Navigation:** `News`, `Trending` (multi-source stories), `Saved` (bookmarks), and `Settings`.
- **Nepali Bikram Sambat (BS) Date:** Displays today's BS date (`पुस १५, २०८३`) in the toolbar and home screen widget.
- **Listen (Text-to-Speech):** Reads articles aloud with Nepali (`ne-NP`) / English voice selection.
- **Customization & Reliability:** Theme (`System` / `Light` / `Dark`), Material You Dynamic Color, font size, language filter (`All` / `नेपाली` / `English`), custom RSS source manager, per-source health badges (`✓` / `⚠`), background sync (`WorkManager`), optional Breaking News alerts, and Home Screen Widget.
- **First-Launch Skeleton Shimmer & Double-Back-to-Exit.**

## Tech Stack
- **Language:** Kotlin (AGP `9.5.3` built-in Kotlin)
- **Build:** Gradle `9.9.4`, `compileSdk 37`, `minSdk 24`, `targetSdk 36`
- **DI:** Hilt `2.61` (KSP `2.3.16`)
- **Storage:** Room `2.8.5` (v2 normalized indexed schema, 14-day auto-pruning)
- **Networking / Parsing:** OkHttp `5.5.1`, RSS Parser `6.1.0`, Jsoup `1.24.1`
- **UI:** Material 3 `1.14.0`, Navigation `2.10.2`, Glide `5.0.5`, Chrome Custom Tabs `1.10.0`
- **Background:** WorkManager `2.12.0`

## Running Tests & Build
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew assembleRelease
```
