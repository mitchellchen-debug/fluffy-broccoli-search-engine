#!/usr/bin/env bash
# Builds the app and starts it.
# Usage: bash build/run.sh          normal speed
#        bash build/run.sh --slow   demo mode: each document takes about 1.5 s to search,
#                                   so the progress bar and Cancel can be shown live
set -euo pipefail
source "$(dirname "${BASH_SOURCE[0]}")/env.sh"

bash build/build.sh
DEMO_OPTS=""
if [ "${1:-}" = "--slow" ]; then
    DEMO_OPTS="-Dsearch.demoDelayMs=1500"
    echo "Demo mode: searches are slowed down on purpose (about 1.5 s per document)."
fi
java $DEMO_OPTS -cp out/classes app.App
