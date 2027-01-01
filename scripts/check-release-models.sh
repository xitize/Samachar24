#!/usr/bin/env bash
# Gson reads these classes by field name. Fails if the release shrinker renamed or removed any field.
# Run after: ./gradlew minifyReleaseWithR8
set -euo pipefail
cd "$(dirname "$0")/.."

kept=app/build/outputs/mapping/release/seeds.txt # everything R8 kept under its original name
base=com.kshitiz.samachar24
failed=0

check() {
  local class="$base.$1"
  shift
  for field in "$@"; do
    # Lines look like "com.example.Model: java.lang.String name"
    if ! awk -v class="$class:" -v field="$field" '$1 == class && $NF == field { found = 1 } END { exit !found }' "$kept"; then
      echo "Release build lost $class.$field. Check app/proguard-rules.pro."
      failed=1
    fi
  done
}

check 'data.repository.NewsRepository$RssCatalogPayload' feeds
check 'data.repository.NewsRepository$RssCatalogEntry' id name url image category language
check 'data.repository.LiveMediaRepository$CatalogPayload' radio tv
check 'data.repository.LiveMediaRepository$CatalogEntry' id title subtitle streamUrl logoUrl isHls category
check 'data.model.LiveMediaSource' id title subtitle streamUrl logoUrl type isHls category
check 'data.model.MediaType' FM_RADIO LIVE_TV

if [ "$failed" -eq 0 ]; then
  echo "All JSON models are intact in the release build."
fi
exit "$failed"
