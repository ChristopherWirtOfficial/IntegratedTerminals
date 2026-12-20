#!/usr/bin/env bash
# Rebuilds the patched Integrated Terminals jar for the ATM10 To the Sky instance without Gradle:
# compiles the changed source files against the game's own libraries and the installed mods,
# runs the unit tests and the rig that belong to the changes, then swaps the resulting classes
# into a copy of the official 1.11.3 jar.
# Needs a JDK 21 (javac, jar) and python on the PATH, and JUnit 4.12 with hamcrest-core 1.3 in ~/.m2. Run from Git Bash.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
main="$here/../src/main/java/org/cyclops/integratedterminals"
test="$here/../src/test/java/org/cyclops/integratedterminals"
work="$here/work"
res="$(cygpath -m "$here/../src/main/resources")"
rm -rf "$work/classes" "$work/tests" "$work/rigcls"
mkdir -p "$work/classes" "$work/tests" "$work/rigcls" "$work/marker"
python -I "$here/rig/mkcp.py" "$work/cp.args"
junit="$(cygpath -m ~/.m2/repository/junit/junit/4.12/junit-4.12.jar);$(cygpath -m ~/.m2/repository/org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar)"
cd "$work"
# The mod makes two GuiGraphics methods public when the game loads; do the same for the compiler.
lib="$(cygpath -m "$APPDATA/PrismLauncher/libraries")"
asm="$lib/org/ow2/asm/asm/9.10.1/asm-9.10.1.jar"
rm -rf opened tools; mkdir -p opened tools
javac -cp "$asm" -d tools "$(cygpath -w "$here/rig/tools/OpenUp.java")"
echo "-cp \"tools;$asm\"" > tools.args
java @tools.args OpenUp "$lib/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar" net/minecraft/client/gui/GuiGraphics opened
sed -E 's|^-cp "|-cp "opened;|' cp.args > compile.args
javac -proc:none --release 21 -g -encoding UTF-8 -Xlint:none @compile.args -d classes \
    "$(cygpath -w "$main/core/terminalstorage/TerminalStorageIngredientViews.java")" \
    "$(cygpath -w "$main/core/terminalstorage/TerminalStorageTabIngredientComponentClient.java")" \
    "$(cygpath -w "$main/inventory/container/ContainerTerminalStorageCraftingPlanBase.java")" \
    "$(cygpath -w "$main/client/gui/container/ContainerScreenTerminalStorageCraftingPlan.java")" \
    "$(cygpath -w "$main/client/gui/container/ContainerScreenTerminalStorage.java")" \
    "$(cygpath -w "$main/client/gui/container/SearchFieldState.java")" \
    "$(cygpath -w "$main/modcompat/integratedcrafting/TerminalStorageTabIngredientCraftingHandlerCraftingNetwork.java")" \
    "$(cygpath -w "$main/modcompat/integratedcrafting/SharedDependencyTree.java")" \
    "$(cygpath -w "$main/client/gui/container/component/GuiCraftingPlanFlat.java")" \
    "$(cygpath -w "$main/IntegratedTerminals.java")" \
    "$(cygpath -w "$main/RegistryEntries.java")" \
    "$(cygpath -w "$main/proxy/ClientProxy.java")" \
    "$(cygpath -w "$main/proxy/CommonProxy.java")" \
    "$(cygpath -w "$main/core/client/gui/CraftingJobGuiData.java")" \
    "$(cygpath -w "$main/client/gui/container/ContainerScreenTerminalCraftingJobs.java")" \
    "$(cygpath -w "$main/client/gui/container/ContainerScreenTerminalCraftingJobsPlan.java")" \
    "$(cygpath -w "$main/inventory/container/ContainerTerminalCraftingJobs.java")" \
    "$(cygpath -w "$main/inventory/container/ContainerTerminalCraftingJobsPlan.java")" \
    "$(cygpath -w "$main/inventory/container/ContainerTerminalCraftingJobsConfig.java")" \
    "$(cygpath -w "$main/inventory/container/ContainerTerminalCraftingJobsPlanConfig.java")" \
    "$(cygpath -w "$main/inventory/container/ContainerTerminalCraftingJobsItem.java")" \
    "$(cygpath -w "$main/inventory/container/ContainerTerminalCraftingJobsItemConfig.java")" \
    "$(cygpath -w "$main/inventory/container/ContainerTerminalCraftingJobsPlanItem.java")" \
    "$(cygpath -w "$main/inventory/container/ContainerTerminalCraftingJobsPlanItemConfig.java")" \
    "$(cygpath -w "$main/item/ItemTerminalPortable.java")" \
    "$(cygpath -w "$main/item/ItemTerminalStoragePortable.java")" \
    "$(cygpath -w "$main/item/ItemTerminalCraftingJobPortable.java")" \
    "$(cygpath -w "$main/item/ItemTerminalCraftingJobPortableConfig.java")" \
    "$(cygpath -w "$main/network/packet/OpenCraftingJobsItemGuiPacket.java")" \
    "$(cygpath -w "$main/network/packet/OpenCraftingJobsPlanItemGuiPacket.java")" \
    "$(cygpath -w "$main/network/packet/CancelCraftingJobItemPacket.java")" \
    "$(cygpath -w "$main/network/packet/OpenCraftingJobsPlanGuiPacket.java")"

sed -E 's|^-cp "|-cp "tests;rigcls;classes;'"$junit"';|' cp.args > test.args
javac -proc:none --release 21 -encoding UTF-8 -Xlint:none -nowarn @test.args -d tests \
    "$(cygpath -w "$test/core/terminalstorage/TestTerminalStorageIngredientViews.java")" \
    "$(cygpath -w "$test/client/gui/container/component/TestGuiCraftingPlanFlatChanges.java")" \
    "$(cygpath -w "$test/client/gui/container/TestSearchFieldState.java")" \
    "$(cygpath -w "$test/modcompat/integratedcrafting/TestSharedDependencyTree.java")" \
    "$(cygpath -w "$test/modcompat/integratedcrafting/TestTerminalStorageTabIngredientCraftingHandlerCraftingNetwork.java")"
javac -proc:none --release 21 -encoding UTF-8 -Xlint:none -nowarn @test.args -d rigcls \
    "$(cygpath -w "$here/rig/org/cyclops/integratedterminals/client/gui/container/component/PlanChangesRig.java")" 2>/dev/null
echo "===== unit tests"
java @test.args org.junit.runner.JUnitCore \
    org.cyclops.integratedterminals.core.terminalstorage.TestTerminalStorageIngredientViews \
    org.cyclops.integratedterminals.client.gui.container.component.TestGuiCraftingPlanFlatChanges \
    org.cyclops.integratedterminals.client.gui.container.TestSearchFieldState \
    org.cyclops.integratedterminals.modcompat.integratedcrafting.TestSharedDependencyTree \
    org.cyclops.integratedterminals.modcompat.integratedcrafting.TestTerminalStorageTabIngredientCraftingHandlerCraftingNetwork | grep -E "^OK|^Tests run|^[0-9]+\)"
echo "===== plan changes on real item stacks"
java @test.args org.cyclops.integratedterminals.client.gui.container.component.PlanChangesRig 2>&1 | grep -v WARN

cp "$here/original/integratedterminals-1.21.1-neoforge-1.11.3.jar" "$work/integratedterminals-1.21.1-neoforge-1.11.3.jar"
cp "$here/PATCHED-README.txt" "$work/marker/"
jar uf integratedterminals-1.21.1-neoforge-1.11.3.jar -C classes org -C marker PATCHED-README.txt
# The files of the portable crafting job terminal: new ones, and two that list it
jar uf integratedterminals-1.21.1-neoforge-1.11.3.jar \
    -C "$res" assets/integratedterminals/textures/item/terminal_crafting_job_portable.png \
    -C "$res" assets/integratedterminals/models/item/terminal_crafting_job_portable.json \
    -C "$res" assets/integratedterminals/lang/en_us.json \
    -C "$res" assets/minecraft/atlases/blocks.json \
    -C "$res" data/integratedterminals/recipe/crafting/terminal_crafting_job_portable.json
cp integratedterminals-1.21.1-neoforge-1.11.3.jar "$here/integratedterminals-1.21.1-neoforge-1.11.3-patched.jar"
echo "built: $here/integratedterminals-1.21.1-neoforge-1.11.3-patched.jar"
