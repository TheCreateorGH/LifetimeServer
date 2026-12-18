#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="/root/LifetimeServer"
LIBS_DIR="$PROJECT_DIR/build/libs"
PLUGINS_DIR="/root/testserver/plugins"

echo "==> Cleaning old build artifacts and plugin jars..."
rm -fv "$LIBS_DIR"/*
rm -fv "$PLUGINS_DIR"/LifetimeServer-*.jar

echo "==> Building LifetimeServer..."
(
  cd "$PROJECT_DIR"
  ./gradlew build
)

echo "==> Locating built jar..."
mapfile -t JARS < <(
  find "$LIBS_DIR" -maxdepth 1 -type f -name 'LifetimeServer-*.jar' ! -name 'LifetimeServer-*-all.jar' | sort
)

if [ "${#JARS[@]}" -eq 0 ]; then
  echo "ERROR: No matching LifetimeServer jar found in $LIBS_DIR" >&2
  exit 1
fi

echo "==> Copying jar(s) to $PLUGINS_DIR..."
for jar in "${JARS[@]}"; do
  cp -v "$jar" "$PLUGINS_DIR/"
done

echo "==> Done. Current jars in $PLUGINS_DIR:"
ls -lh "$PLUGINS_DIR"/LifetimeServer-*.jar
