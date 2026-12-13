#!/usr/bin/env bash
#
# Generates projects from this checkout with the starter CLI and builds them, so a change to the
# template or the generator that produces a project that doesn't compile fails here.
#
# Module mode only: a lib mode project builds against the published starter artifacts, which lag
# the template until the next release.
#
# Usage (from the repository root):
#   .github/scripts/generator-compile-gate.sh
#
# Environment:
#   WORK_DIR  where projects are generated (default: a new temp folder)
#   CONFIGS   space-separated configs to build (default: all of them): required, database,
#             analytics, notifications, purchases, remoteconfig, all
#   TASK      Gradle task run in each project (default: :androidApp:assembleDebug)

set -euo pipefail

ROOT="$(git rev-parse --show-toplevel)"
WORK_DIR="${WORK_DIR:-$(mktemp -d)}"
CONFIGS="${CONFIGS:-required database analytics notifications purchases remoteconfig all}"
TASK="${TASK:-:androidApp:assembleDebug}"

cd "$ROOT"
./gradlew :generator:cli:assembleStarterCliNpm --console=plain

# The template as committed (HEAD), like a release zip.
git archive --format=zip --prefix=starter/ HEAD -o "$WORK_DIR/template.zip"

for config in $CONFIGS; do
  case "$config" in
    required) modules="feature-core-data" ;; # a required id: only required modules
    database) modules="feature-database" ;;
    analytics) modules="feature-analytics-data,feature-analytics-data-firebase" ;;
    notifications) modules="feature-notifications-local,feature-notifications-push" ;;
    purchases) modules="feature-purchases-data,feature-purchases-presentation" ;;
    remoteconfig) modules="feature-remote-config-data,feature-remote-config-presentation" ;;
    all) modules="all" ;;
    *) echo "Unknown config: $config" >&2; exit 1 ;;
  esac
  name="Gate$(printf %s "${config:0:1}" | tr a-z A-Z)${config:1}" # bash 3 has no ${x^}
  echo "::group::Generate $name (module mode, modules=$modules)"
  node "$ROOT/generator/cli/npm-package/bin/starter.js" create \
    --name "$name" \
    --package "com.example.gate.$config" \
    --mode module \
    --feature notes \
    --modules "$modules" \
    --no-workflows \
    --output "$WORK_DIR/$name.zip" \
    --zip "$WORK_DIR/template.zip" </dev/null
  echo "::endgroup::"

  echo "::group::Build $name ($TASK)"
  (cd "$WORK_DIR/$name" && ./gradlew "$TASK" --console=plain)
  echo "::endgroup::"
done

echo "Every generated project built: $CONFIGS"
