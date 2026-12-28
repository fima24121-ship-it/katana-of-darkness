#!/usr/bin/env sh
set -eu
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
VERSION=7.6.4
GRADLE_USER_HOME=${GRADLE_USER_HOME:-"$HOME/.gradle"}
DIST="$GRADLE_USER_HOME/wrapper/dists/gradle-$VERSION-bin/kod-bootstrap"
GRADLE="$DIST/gradle-$VERSION/bin/gradle"
if [ ! -x "$GRADLE" ]; then
  mkdir -p "$DIST"
  ZIP="$DIST/gradle-$VERSION-bin.zip"
  if command -v curl >/dev/null 2>&1; then curl -fL --retry 3 "https://services.gradle.org/distributions/gradle-$VERSION-bin.zip" -o "$ZIP"
  elif command -v wget >/dev/null 2>&1; then wget -O "$ZIP" "https://services.gradle.org/distributions/gradle-$VERSION-bin.zip"
  else echo 'curl or wget is required to bootstrap Gradle.' >&2; exit 1; fi
  command -v unzip >/dev/null 2>&1 || { echo 'unzip is required to bootstrap Gradle.' >&2; exit 1; }
  unzip -q -o "$ZIP" -d "$DIST"
  rm -f "$ZIP"
fi
exec "$GRADLE" "$@"
