# Contributing to Samachar24

Thank you for helping! Bug reports, translations, news sources and code are all welcome, in English or Nepali.

## Report a problem
[Open an issue](https://github.com/xitize/Samachar24/issues/new/choose). For security problems, see [SECURITY.md](SECURITY.md) instead.

## Build the app
You need JDK 21 and the Android SDK. Open the project in Android Studio, or run:

```bash
./gradlew assembleDebug
```

## Before a pull request
1. For larger changes, open an issue first so we can agree on the idea.
2. Branch from `master`, and keep each pull request to one change.
3. Run the checks:

   ```bash
   ./gradlew testDebugUnitTest lintDebug
   ```

4. Add a test for changes in behavior, and a screenshot for visual ones.

[AGENTS.md](AGENTS.md) describes the code structure and style.

## Add a news source
Add it to both `rss_sources_catalog.json` and `usecase/FeedsUrl.kt`, which is the offline copy. The feed must be public, work over `https`, and be updated regularly.

## Add a radio or TV station
Add it to `live_media_catalog.json`. Only add streams that the station itself offers to the public.

## Translations
Interface text is in `app/src/main/res/values/strings.xml` (English) and `values-ne/strings.xml` (Nepali). Corrections from native speakers are especially welcome.

## License
Contributions are released under the project's [GPL-3.0 license](LICENSE).
