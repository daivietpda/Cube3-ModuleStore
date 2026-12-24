#!/usr/bin/env bash
# Runs Speaker.java on a desktop JVM against stand-ins for Android's audio classes.
set -euo pipefail
unset JAVA_TOOL_OPTIONS
cd "$(dirname "$0")/.."
T=$(mktemp -d); trap 'kill $P 2>/dev/null || true; rm -rf "$T"' EXIT; P=
mkdir "$T/c" "$T/mod" "$T/state"
javac -nowarn --release 8 -d "$T/c" src/cube3/*.java $(find tests/stubs -name '*.java') 2>/dev/null
run() { java -Dforce.file="$T/force" -cp "$T/c" cube3.Speaker "$@"; }
is() { [ "$(cat "$T/force")" = "$1" ] || { echo "FAIL $2: force=$(cat "$T/force"), want $1"; exit 1; }; echo "ok   $2"; }
echo 0 > "$T/force"; run get | grep -q 'current=0'; run try 1 | tail -1; is 0 "try restores"
echo off > "$T/state/mode"; run daemon "$T/mod" "$T/state" & P=$!
sleep 2; is 0 "off leaves the route alone"
echo on > "$T/state/mode"; sleep 2; is 1 "on picks the speaker"
echo 11 > "$T/force"; sleep 2; is 1 "on holds after Fire OS changes the route"
echo off > "$T/state/mode"; sleep 2; is 11 "off restores the latest Fire OS value"
echo 5 > "$T/force"; sleep 2; is 5 "off ignores later changes"
echo on > "$T/state/mode"; sleep 2; is 1 "on again"
touch "$T/mod/disable"; sleep 2; is 5 "turning the module off restores the route"
kill -0 $P 2>/dev/null && { echo "FAIL daemon still running"; exit 1; }; P=
echo "ok   daemon leaves"; cat "$T/state/status"
