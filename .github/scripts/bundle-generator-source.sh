#!/usr/bin/env bash
#
# Bundles the starter source for the web generator (served at /generator/ on the docs site).
#
# GitHub's zipball redirect to codeload sends no CORS headers, so the browser cannot download
# release source itself. This script stores the source next to the web app instead:
#   <out-dir>/source/<version>.zip   stored (zip -0), tooling stripped, no root directory
#   <out-dir>/source/manifest.json   {"version":"<version>","file":"<version>.zip"}
#
# The release is the newest non-draft, non-prerelease tag inside [MIN_VERSION, MAX_VERSION]
# of StarterProjectSourceCodeProvider.kt. Tags look like 0.6.1; older ones look like v0.4.0.
#
# Usage: bundle-generator-source.sh <owner/repo> <out-dir>
#   Needs gh authenticated (GH_TOKEN in CI).
#   SOURCE_ZIP=<path>  use a local zipball instead of downloading the release (local dry-runs).
#   TAGS_FILE=<path>   read release tags (one per line) instead of listing releases via gh.

set -euo pipefail

REPO="${1:?usage: bundle-generator-source.sh <owner/repo> <out-dir>}"
OUT_DIR="${2:?usage: bundle-generator-source.sh <owner/repo> <out-dir>}"
PROVIDER="generator/data/src/commonMain/kotlin/com/kmpstarter/generator_data/interfaces/StarterProjectSourceCodeProvider.kt"

# Paths removed from the source root: docs/generator tooling that generated projects never need.
STRIP_PATHS=(docs generator site .git zensical.toml mkdocs.yml AGENTS.md CLAUDE.md .agents .cursor .run temp.txt kotlin-js-store)

read_const() {
  sed -n "s/.*const val $1 *= *\"\([^\"]*\)\".*/\1/p" "$PROVIDER" | head -n 1
}

# True when $1 <= $2 in version order.
version_le() {
  [ "$(printf '%s\n%s\n' "$1" "$2" | sort -V | head -n 1)" = "$1" ]
}

MIN_VERSION="$(read_const MIN_VERSION)"
MAX_VERSION="$(read_const MAX_VERSION)"
if [ -z "$MIN_VERSION" ] || [ -z "$MAX_VERSION" ]; then
  echo "::error::Could not read MIN_VERSION/MAX_VERSION from $PROVIDER"
  exit 1
fi
echo "Supported source range: [$MIN_VERSION, $MAX_VERSION]"

if [ -n "${TAGS_FILE:-}" ]; then
  TAGS="$(cat "$TAGS_FILE")"
else
  TAGS="$(gh api --paginate "repos/$REPO/releases" \
    --jq '.[] | select(.draft == false and .prerelease == false) | .tag_name')"
fi

# "<version> <tag>" for each tag in range, newest last.
CANDIDATES="$(
  while IFS= read -r tag; do
    [ -n "$tag" ] || continue
    version="${tag#v}"
    [[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || continue
    if version_le "$MIN_VERSION" "$version" && version_le "$version" "$MAX_VERSION"; then
      printf '%s %s\n' "$version" "$tag"
    fi
  done <<< "$TAGS" | sort -V -k1,1
)"

if [ -z "$CANDIDATES" ]; then
  echo "::error::No published release tag inside [$MIN_VERSION, $MAX_VERSION]. Release tags seen:"
  echo "$TAGS"
  exit 1
fi

VERSION="$(tail -n 1 <<< "$CANDIDATES" | cut -d ' ' -f 1)"
TAG="$(tail -n 1 <<< "$CANDIDATES" | cut -d ' ' -f 2)"
echo "Picked release tag $TAG (version $VERSION)"

WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT

if [ -n "${SOURCE_ZIP:-}" ]; then
  echo "Using local zipball $SOURCE_ZIP instead of downloading $TAG"
  cp "$SOURCE_ZIP" "$WORK_DIR/zipball.zip"
else
  gh api "repos/$REPO/zipball/$TAG" > "$WORK_DIR/zipball.zip"
fi

mkdir "$WORK_DIR/extract"
unzip -q "$WORK_DIR/zipball.zip" -d "$WORK_DIR/extract"

# The zipball has a single root directory (<owner>-<repo>-<sha>/); flatten it away.
shopt -s dotglob nullglob
ROOT_ENTRIES=("$WORK_DIR/extract"/*)
shopt -u dotglob nullglob
if [ "${#ROOT_ENTRIES[@]}" -ne 1 ] || [ ! -d "${ROOT_ENTRIES[0]}" ]; then
  echo "::error::Expected a single root directory in the zipball, found ${#ROOT_ENTRIES[@]} entries"
  exit 1
fi
SOURCE_ROOT="${ROOT_ENTRIES[0]}"

for path in "${STRIP_PATHS[@]}"; do
  rm -rf "${SOURCE_ROOT:?}/$path"
done

mkdir -p "$OUT_DIR/source"
OUT_SOURCE_DIR="$(cd "$OUT_DIR/source" && pwd)"
rm -f "$OUT_SOURCE_DIR/$VERSION.zip"
(cd "$SOURCE_ROOT" && zip -0 -r -q -X "$OUT_SOURCE_DIR/$VERSION.zip" .)
printf '{"version":"%s","file":"%s.zip"}\n' "$VERSION" "$VERSION" > "$OUT_SOURCE_DIR/manifest.json"

echo "Wrote $OUT_SOURCE_DIR/$VERSION.zip and manifest.json:"
cat "$OUT_SOURCE_DIR/manifest.json"
