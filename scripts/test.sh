#!/bin/sh
# Compiles the game and its headless test harnesses, then runs them.
# Each harness is a main() class: exit code 0 means it passed.
set -eu
PROJECT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$PROJECT_DIR"
. "$PROJECT_DIR/scripts/jdk.sh"

OUT=build/tests
rm -rf "$OUT"
mkdir -p "$OUT/classes" "$OUT/test-classes" "$OUT/logs"
find innerProy/src -type f -name '*.java' | LC_ALL=C sort | sed 's/.*/"&"/' > "$OUT/sources.txt"
find tests -type f -name '*.java' | LC_ALL=C sort | sed 's/.*/"&"/' > "$OUT/test-sources.txt"

case "$(uname -s)" in MINGW*|MSYS*|CYGWIN*) SEP=';' ;; *) SEP=':' ;; esac
"$JDK_BIN/javac" --release "$JDK_MAJOR" -encoding UTF-8 -cp 'lib/*' -d "$OUT/classes" @"$OUT/sources.txt"
"$JDK_BIN/javac" --release "$JDK_MAJOR" -encoding UTF-8 -cp "$OUT/classes${SEP}lib/*" -d "$OUT/test-classes" @"$OUT/test-sources.txt"

TESTS='achievements.ReceiptRecoveryTest
activation.Screen.MatchHandoffTest
game.offline.NotebookTest
Networking.server.MatchLifecycleTest
Networking.server.AdminCommandTest
Networking.transport.TransportTest
utils.JDBC.ManagedPortTest
game.turns.MovementEquivalenceTest
mockClasses.testing.DeckManagerTest
mockClasses.testing.GameStartTest
mockClasses.testing.LobbyNetworkTest
mockClasses.testing.PlayableMatchMockTest
mockClasses.testing.ProfileStatisticsIntegrationTest
mockClasses.testing.BluetoothTransportTest'

passed=0; failed=0
for test in $TESTS; do
  if "$JDK_BIN/java" -Djava.awt.headless=true -cp "$OUT/test-classes${SEP}$OUT/classes${SEP}lib/*" "$test" > "$OUT/logs/$test.log" 2>&1; then
    passed=$((passed + 1)); echo "PASS $test"
  else
    failed=$((failed + 1)); echo "FAIL $test (see $OUT/logs/$test.log)"
  fi
done
echo "Passed: $passed  Failed: $failed"
[ "$failed" -eq 0 ]
