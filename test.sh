#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p build/test-classes
find src/main/java tests -name '*.java' -print > build/test-sources.txt
javac --release 17 -encoding UTF-8 -d build/test-classes @build/test-sources.txt
exec java -Dfile.encoding=UTF-8 -cp build/test-classes ru.mirea.cargograph.TestSuite "$@"
