# Google Play releases

Google Play has this app as an update to "Nepali News" 0.7.8 (build 2), so builds start at 3.

## Setup (once per computer)
1. Install fastlane: `brew install fastlane`
2. Put a Google Play service account key at `~/.samachar24/play-service-account.json` and run `chmod 600` on it. To keep it elsewhere, set `SAMACHAR_PLAY_KEY` to its path. In Play Console, its account needs release and store listing access to this app.
3. Put the upload signing details in `keystore.properties`.

Neither file may be committed.

## Commands
| Command | What it does |
|---|---|
| `fastlane status` | Shows which builds are on Google Play |
| `fastlane check` | Checks the listing text against Google's limits |
| `fastlane build` | Runs the tests and lint, and builds the signed bundle |
| `fastlane beta` | Builds and uploads to internal testing |
| `fastlane release` | Builds and uploads to production as a draft, which you release in Play Console |
| `fastlane listing` | Uploads the listing text and images, after asking |

Add `dry_run:true` to `beta`, `release` or `listing` to have Google Play check everything without keeping it.

## For each release
1. Raise `versionCode`, and `versionName` if needed, in `app/build.gradle`.
2. Write the notes in `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt` (at most 500 characters).
3. Commit, then run `fastlane beta`, and try that build on a phone.
4. Raise `versionCode` again with its own notes, commit, and run `fastlane release`. Or promote the tested build in Play Console.

After an upload, open Play Console, then Publishing overview, and send the changes for review. Google Play requires this step for this app.

## Listing
The text, icon, feature graphic and screenshots are in `fastlane/metadata/android/en-US/`.

## Only in Play Console
- Privacy policy address: `https://xitize.github.io/Samachar24/privacy-policy` (from `docs/privacy-policy.md`, through GitHub Pages).
- Data safety: the app has no analytics, ads or accounts, and sends nothing to the developer, so the draft answer is that no data is collected or shared. Update this and the policy if that changes.
- The news app declaration.
- The foreground service declaration for media playback.
