#!/usr/bin/env bash
# Downloads the build's Gradle plugins before a CI job's real step, retrying a download that fails.
#
# Configuring the build resolves every plugin it applies; --dry-run configures it without running any
# task. On fresh CI runners that download occasionally fails: twice in this repository's first 21 jobs,
# a job stopped at "Plugin [id: ...] was not found" and passed on a re-run. So try up to three times,
# RETRY_PAUSE seconds apart (30 by default), the later attempts with --refresh-dependencies in case
# Gradle remembered the failure. A real error in the build scripts fails all three attempts, so it
# still fails the job; compile errors and test failures happen later, in the real step, never retried.
#
# Usage: .github/scripts/resolve-build.sh <the tasks the job will run>
set -u
pause=${RETRY_PAUSE:-30}
for attempt in 1 2 3; do
  if [ "$attempt" -eq 1 ]; then
    ./gradlew --dry-run "$@" && exit 0
  else
    ./gradlew --dry-run --refresh-dependencies "$@" && exit 0
  fi
  if [ "$attempt" -lt 3 ]; then
    echo "::warning::Configuring the build failed (attempt $attempt of 3); trying again in $pause s"
    sleep "$pause"
  fi
done
echo "::error::Configuring the build failed three times"
exit 1
