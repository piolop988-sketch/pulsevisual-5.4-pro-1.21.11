#!/usr/bin/env bash
set -e
echo "[Pulse Visual 3.0 Pro] Building mod for Minecraft 1.21.11 (Fabric)..."
if ! command -v gradle >/dev/null 2>&1; then
  echo "Gradle not found. Install JDK 21 and Gradle 9.2+, or use GitHub Actions (.github/workflows/build.yml)."
  exit 1
fi
gradle build --no-daemon
echo "Done! Your JAR is in build/libs/"
