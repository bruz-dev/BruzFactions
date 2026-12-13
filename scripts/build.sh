#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if ! command -v gradle >/dev/null; then echo 'Install Gradle 9.2.1 and JDK 21 first.' >&2; exit 1; fi
gradle clean build
