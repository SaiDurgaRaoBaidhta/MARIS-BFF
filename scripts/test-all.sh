#!/usr/bin/env bash
# Runs every middleware test. Run it before every commit; CI runs the same.
#   ./scripts/test-all.sh            unit, API, parity and engine tests (no backend needed)
#   ./scripts/test-all.sh --live     also the read-only tests against the real local backend
#                                    (needs MARIS_LIVE_GROUP and MARIS_LIVE_PASSWORD, Tomcat on :8080)
# The UI has its own tests in the maris-ui repo (tsc, eslint, vitest, build).
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home}"
echo "== middleware: unit, API, parity, engine tests"
mvn -q test
if [[ "${1:-}" == "--live" ]]; then
  echo "== middleware: live read-only tests against the real backend"
  mvn -q test -Plive
fi
echo "All tests passed."
