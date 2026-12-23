#!/usr/bin/env bash
# Jalankan CariBahasa (backend Java) di Linux / macOS / Git Bash
cd "$(dirname "$0")" || exit 1
mkdir -p out
javac -encoding UTF-8 -d out src/caribahasa/*.java || exit 1
java -cp out caribahasa.Server 3001
