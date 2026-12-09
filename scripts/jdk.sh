#!/bin/sh
# JDK discovery: never installs software.
if [ -n "${JAVA_HOME:-}" ]; then
  JDK_BIN="$JAVA_HOME/bin"
elif [ "$(uname -s)" = Darwin ] && [ -x /usr/libexec/java_home ]; then
  JAVA_HOME=$(/usr/libexec/java_home -v '25+' 2>/dev/null || /usr/libexec/java_home -v '21+' 2>/dev/null || true)
  JDK_BIN="$JAVA_HOME/bin"
else
  JDK_BIN=$(dirname "$(command -v javac || echo /nonexistent/javac)")
fi
for tool in java javac jar jlink jpackage; do
  [ -x "$JDK_BIN/$tool" ] || { echo "Missing $tool. Set JAVA_HOME to a full JDK 21+ (25 recommended)." >&2; exit 1; }
done
JDK_MAJOR=$("$JDK_BIN/javac" -version 2>&1 | awk '{print $2}' | cut -d. -f1 | cut -d- -f1)
[ "$JDK_MAJOR" -ge 21 ] 2>/dev/null || { echo 'JDK 21 or newer required.' >&2; exit 1; }
export JDK_BIN JDK_MAJOR
