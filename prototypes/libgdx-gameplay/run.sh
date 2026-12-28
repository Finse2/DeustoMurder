#!/usr/bin/env sh
# Downloads libGDX from Maven Central (checking each SHA-1), compiles and starts the simulation.
# Extra arguments go to the program, for example: sh run.sh --play
set -eu
cd "$(dirname "$0")"
REPO=https://repo.maven.apache.org/maven2

case "$(uname -s)" in
  MINGW*|MSYS*|CYGWIN*) NATIVES=natives-windows; SEP=';'; JVM_EXTRA='' ;;
  Darwin) [ "$(uname -m)" = arm64 ] && NATIVES=natives-macos-arm64 || NATIVES=natives-macos; SEP=':'; JVM_EXTRA='-XstartOnFirstThread' ;;
  *) NATIVES=natives-linux; SEP=':'; JVM_EXTRA='' ;;
esac
command -v shasum >/dev/null 2>&1 && SHA1='shasum -a 1' || SHA1='sha1sum'

mkdir -p lib
grep -v '^#' deps.txt | sed "s/{natives}/$NATIVES/" | while IFS=: read -r group artifact version classifier; do
  [ -n "$group" ] || continue
  file="$artifact-$version${classifier:+-$classifier}.jar"
  [ -f "lib/$file" ] && continue
  url="$REPO/$(echo "$group" | tr . /)/$artifact/$version/$file"
  echo "Descargando $file"
  curl -fsSL -o "lib/$file.part" "$url"
  expected=$(curl -fsSL "$url.sha1" | cut -c1-40)
  actual=$($SHA1 "lib/$file.part" | cut -c1-40)
  if [ "$expected" != "$actual" ]; then rm -f "lib/$file.part"; echo "SHA-1 incorrecto en $file" >&2; exit 1; fi
  mv "lib/$file.part" "lib/$file"
done

rm -rf build/classes
javac -encoding UTF-8 --release 17 -cp "lib/*" -d build/classes $(find src -name '*.java')
# shellcheck disable=SC2086
exec java $JVM_EXTRA --enable-native-access=ALL-UNNAMED -cp "build/classes${SEP}lib/*" deustomurder.gdx.DesktopLauncher "$@"
