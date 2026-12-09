#!/bin/sh
set -eu
PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$PROJECT_DIR"
. "$PROJECT_DIR/scripts/jdk.sh"
[ -f innerProy/src/utils/AppPaths.java ] || { echo 'Install the AppBuilder files first (see BUILD_APP_README.txt).' >&2; exit 1; }
[ -f lib/rqlite-jdbc-10.6.1.0.jar ] || { echo 'Missing lib/rqlite-jdbc-10.6.1.0.jar. Use the complete DeustoMurder repository.' >&2; exit 1; }
rm -rf build/appbuilder/classes
mkdir -p build/appbuilder/classes
find innerProy/src -type f -name '*.java' | LC_ALL=C sort | sed 's/.*/"&"/' > build/appbuilder/sources.txt
"$JDK_BIN/javac" --release "$JDK_MAJOR" -encoding UTF-8 -cp 'lib/*' -d build/appbuilder/classes @build/appbuilder/sources.txt
echo 'Compiled DeustoMurder.'
