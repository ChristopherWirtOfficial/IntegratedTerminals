# Local patched build of Integrated Terminals 1.11.3

Source: this checkout (tag `1.21.1-1.11.3`, branch `fix/storage-terminal-change-event-freeze`, changes not committed).

| File | What it is |
| --- | --- |
| `integratedterminals-1.21.1-neoforge-1.11.3-patched.jar` | The jar installed in the ATM10 To the Sky instance's `mods` folder (there under the official file name). |
| `original/integratedterminals-1.21.1-neoforge-1.11.3.jar` | The official jar, unchanged. |
| `storage-terminal-change-event-freeze.patch` | The source change (`git diff`), including the new helper class and its unit test. |
| `build.sh` | Rebuilds the patched jar with `javac` and `jar` only. |
| `rig/` | Test rig: `Rig.java` drives the original and the patched tab class with the same random events and `compare.py` compares what they show; `Bench.java` times the freeze scenario. |

## Why not Gradle

The project's Gradle build downloads its Cyclops dependencies from GitHub Packages, which needs a token with the
`read:packages` scope. `build.sh` compiles the two changed files against the libraries and mods the game already has,
and swaps the classes into a copy of the official jar, so every other entry stays identical.

## Going back to the official jar

Close the game, then copy `original/integratedterminals-1.21.1-neoforge-1.11.3.jar` over the jar of the same name in
the instance's `minecraft/mods` folder. Updating the mod or the pack in the launcher also replaces the patched jar.

## Running the comparison again

```bash
cd local-build && ./build.sh
# then compile rig/Rig.java against work/cp.args and run it twice:
# once with the official jar on the classpath, once with work/classes in front of it
```
