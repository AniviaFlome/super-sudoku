#!/usr/bin/env bash
set -euo pipefail

for attempt in 1 2 3; do
  set +e
  ./gradlew :app:connectedDebugAndroidTest --no-daemon 2>&1 | tee /tmp/gradle-test.log
  status=${PIPESTATUS[0]}
  set -e
  if [ "$status" -eq 0 ]; then
    exit 0
  fi
  if [ "$attempt" -lt 3 ] && grep -qE "status code 429|Could not resolve all files" /tmp/gradle-test.log; then
    echo "Transient dependency resolution error (attempt $attempt/3); retrying in $((attempt * 15))s..."
    sleep $((attempt * 15))
  else
    exit "$status"
  fi
done
