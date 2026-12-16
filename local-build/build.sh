#!/usr/bin/env bash
# Rebuilds the patched Integrated Terminals jar for the ATM10 To the Sky instance without Gradle:
# compiles the two changed source files against the game's own libraries and the installed mods,
# then swaps the resulting classes into a copy of the official 1.11.3 jar.
# Needs a JDK 21 (javac, jar) and python on the PATH. Run from Git Bash.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
src="$here/../src/main/java/org/cyclops/integratedterminals/core/terminalstorage"
work="$here/work"
mkdir -p "$work/classes" "$work/marker"
python -I "$here/rig/mkcp.py" "$work/cp.args"
(cd "$work" && javac -proc:none --release 21 -g -encoding UTF-8 -Xlint:none @cp.args -d classes \
    "$(cygpath -w "$src/TerminalStorageIngredientViews.java")" \
    "$(cygpath -w "$src/TerminalStorageTabIngredientComponentClient.java")")
cp "$here/original/integratedterminals-1.21.1-neoforge-1.11.3.jar" "$work/integratedterminals-1.21.1-neoforge-1.11.3.jar"
cp "$here/PATCHED-README.txt" "$work/marker/"
(cd "$work" && jar uf integratedterminals-1.21.1-neoforge-1.11.3.jar -C classes org -C marker PATCHED-README.txt)
echo "built: $work/integratedterminals-1.21.1-neoforge-1.11.3.jar"
