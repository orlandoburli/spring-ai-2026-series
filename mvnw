#!/bin/sh
# Minimal Maven wrapper: downloads the Maven version pinned in
# .mvn/wrapper/maven-wrapper.properties into ~/.m2/wrapper on first use, then runs it.
set -e

BASEDIR=$(cd "$(dirname "$0")" && pwd)
PROPS="$BASEDIR/.mvn/wrapper/maven-wrapper.properties"
URL=$(sed -n 's/^distributionUrl=//p' "$PROPS" | tr -d '\r')
NAME=$(basename "$URL" -bin.zip)
DEST="${MAVEN_USER_HOME:-$HOME/.m2}/wrapper/dists/$NAME"
MVN="$DEST/$NAME/bin/mvn"

if [ ! -x "$MVN" ]; then
  echo "Downloading $NAME..." >&2
  mkdir -p "$DEST"
  TMP="$DEST/download.zip"
  if command -v curl >/dev/null 2>&1; then
    curl -fsSL -o "$TMP" "$URL"
  elif command -v wget >/dev/null 2>&1; then
    wget -q -O "$TMP" "$URL"
  else
    echo "mvnw needs curl or wget to download Maven." >&2
    exit 1
  fi
  if command -v unzip >/dev/null 2>&1; then
    unzip -q -o "$TMP" -d "$DEST"
  else
    (cd "$DEST" && jar xf "$TMP")
    chmod +x "$MVN"
  fi
  rm -f "$TMP"
fi

# MAVEN_PROJECT picks another module, e.g. auth-server/pom.xml.
exec "$MVN" -f "${MAVEN_PROJECT:-$BASEDIR/pom.xml}" "$@"
