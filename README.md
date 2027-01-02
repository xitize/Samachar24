# Samachar24

A modern, fast, ad-free **Nepali News Aggregator** for Android built with Material 3, Dynamic Color, Room, Hilt, and WorkManager.

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.jpg" width="30%" alt="News feed">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.jpg" width="30%" alt="One story from five outlets">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.jpg" width="30%" alt="News feed in dark mode">
</p>

## Download
**[Download the latest APK](https://github.com/xitize/Samachar24/releases/latest)** for Android 7.0 or newer. The release page has the install steps. The app isn't on Google Play yet.

## Features
- **27 Live-Verified Nepali News Sources** across National, English, Business, Sports, and Tech (Online Khabar, BBC Nepali, Gorkhapatra, Naya Patrika, Annapurna Post, Nagarik News, Image Khabar, Nepal Khabar, Desh Sanchar, The Rising Nepal, Clickmandu, HamroKhelkud, Techmandu, and more).
- **Devanagari-Aware Story Clustering:** Automatically groups the same news story across outlets using Nepali spelling normalization, suffix stemming, and n-gram overlap — with **`+N more sources ›`** pills, a comparison Bottom Sheet, and an **"Also covered by"** section inside every article.
- **Auto-Loading Reader View:** Uses site-specific `jsoup` parsers for Nepal's top 11 news outlets to display clean full-article text directly on open, with Chrome Custom Tabs fallback.
- **Bottom Navigation:** `News`, `Trending` (multi-source stories), `Listen` (live FM and TV), and `Saved` (bookmarks). Settings opens from the header.
- **Nepali Bikram Sambat (BS) Date:** Displays today's BS date (`पुस १५, २०८३`) in the toolbar and home screen widget.
- **Listen (Text-to-Speech):** Reads articles aloud with Nepali (`ne-NP`) / English voice selection.
- **Customization & Reliability:** Theme (`System` / `Light` / `Dark`), Material You Dynamic Color, font size, language filter (`All` / `नेपाली` / `English`), custom RSS source manager, per-source health badges (`✓` / `⚠`), background sync (`WorkManager`), optional Breaking News alerts, and Home Screen Widget.
- **English & Nepali Interface:** Follows the system language, or choose one in Settings.
- **First-Launch Skeleton Shimmer & Double-Back-to-Exit.**

## Tech Stack
- **Language:** Kotlin (AGP `9.5.3` built-in Kotlin)
- **Build:** Gradle `9.9.4`, `compileSdk 37`, `minSdk 24`, `targetSdk 36`
- **DI:** Hilt `2.61` (KSP `2.3.16`)
- **Storage:** Room `2.8.5` (v4 schema with bookmarks table, 7-day auto-pruning that keeps bookmarks)
- **Networking / Parsing:** OkHttp `5.5.1`, RSS Parser `6.1.0`, Jsoup `1.24.1`
- **UI:** Material 3 `1.14.0`, Navigation `2.10.2`, Glide `5.0.5`, Chrome Custom Tabs `1.10.0`
- **Background:** WorkManager `2.12.0`

## Running Tests & Build
```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
./gradlew bundleRelease
```

## Play Store Releases
Releases are uploaded with fastlane. See [`docs/play-store.md`](docs/play-store.md).

## Remote Live Media Catalog
Live FM radio and TV stream URLs are listed in [`live_media_catalog.json`](live_media_catalog.json). The app fetches updates from this catalog in the background with the bundled Kotlin list as an offline fallback, so broken stream URLs can be fixed via pull request without shipping an app update.

A weekly GitHub Actions workflow (`.github/workflows/stream-health-check.yml`) automatically verifies all streams in `live_media_catalog.json`.

## Contributing & Privacy
See [CONTRIBUTING.md](CONTRIBUTING.md) to report problems or help out, the [privacy policy](docs/privacy-policy.md) and the [contact page](docs/contact.md).

## License & Branding Notice
The source code of Samachar24 is licensed under the **GNU General Public License v3.0 (GPL-3.0)** — see [`LICENSE`](LICENSE).

The app name **Samachar24**, logo, and branding assets remain the property of the author and may not be used to represent unofficial forks or Play Store re-uploads.

## Disclaimer
Samachar24 is an aggregator of publicly available RSS feeds and publicly accessible live FM radio and TV streams. It does not host, store, or re-broadcast copyrighted media streams itself. All trademarks, news content, and broadcasts belong to their respective owners. For source removal or takedown requests, email apptric.support@gmail.com or open a GitHub issue.
