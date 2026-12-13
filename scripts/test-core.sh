#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac --release 21 -d "$out" src/main/java/com/bruz/factions/core/State.java src/test/java/com/bruz/factions/core/CoreTest.java
java -cp "$out" com.bruz.factions.core.CoreTest
