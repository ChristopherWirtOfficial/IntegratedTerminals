This is Integrated Terminals 1.21.1-neoforge-1.11.3 with a local patch. It is not an official build.

What changed: the client-side storage terminal tab no longer rebuilds its whole ingredient list for
every storage change packet while a slot is selected. With many crafting options (for example an
Attuned Crafting Interface on a crafting table in a large modpack) that froze the client.
Crafting option outputs are also cached between storage changes.

Added 2026-12-16: the crafting plan preview has an amount field. Shortly after the amount is changed,
the plan is calculated again and shown in place, and the flat list marks what changed compared to the
plan shown before (how much more or less is needed and missing, and an outline around what became missing).

Third change: the search box of the storage terminal (placed and portable) has focus as soon as the
terminal opens, with the search of last time selected so that typing replaces it, and it keeps its
focus, text, cursor and selection when the screen rebuilds itself. The screen rebuilds when a tab's
first contents arrive (the item list, then the crafting recipes), which is when typing used to stop.

Fourth change: the crafting job terminal builds each job once. A job split over several crafting
interfaces is needed by every copy of the jobs above it, and the terminal used to repeat it once for every
path to it, which grows exponentially with the depth of the chain and stalled the server for over a
minute. A job reached again is now shown without its dependencies.

Fifth change: when the crafting plan of a request is too large to work out (the time limit in the patched
Integrated Crafting jar, change 11 there), the plan screen says that it gave up, instead of failing without
a word. This needs the patched Integrated Crafting jar: with the official one the game will not load
this class.

Sixth change, a new item: the Portable Crafting Job Terminal. Crafted like the portable storage terminal, from a
crafting job terminal between two crystalized menril chunks, and linked the same way, by right-clicking an
omni-directional connector. It opens the crafting job terminal's list of jobs from anywhere, with the job plans,
cancelling one job and cancelling all. It only finds its network through connectors in loaded chunks, and the
screen closes with a message when the network goes away. A key opens the first one in the inventory; it has
no key by default. The two job screens now ask their menu how to reach the server, so the same screens serve
the part and the item, and the code both portable terminals share moved into ItemTerminalPortable.

Changed or added classes (everything else is byte-for-byte the official 1.11.3 jar):
  org/cyclops/integratedterminals/core/terminalstorage/TerminalStorageTabIngredientComponentClient*.class
  org/cyclops/integratedterminals/core/terminalstorage/TerminalStorageIngredientViews.class
  org/cyclops/integratedterminals/inventory/container/ContainerTerminalStorageCraftingPlanBase.class
  org/cyclops/integratedterminals/client/gui/container/ContainerScreenTerminalStorageCraftingPlan.class
  org/cyclops/integratedterminals/client/gui/container/component/GuiCraftingPlanFlat*.class
  org/cyclops/integratedterminals/client/gui/container/ContainerScreenTerminalStorage*.class
  org/cyclops/integratedterminals/client/gui/container/SearchFieldState.class
  org/cyclops/integratedterminals/modcompat/integratedcrafting/TerminalStorageTabIngredientCraftingHandlerCraftingNetwork*.class
  org/cyclops/integratedterminals/modcompat/integratedcrafting/SharedDependencyTree.class
  org/cyclops/integratedterminals/IntegratedTerminals.class, RegistryEntries.class, proxy/ClientProxy.class, proxy/CommonProxy.class
  org/cyclops/integratedterminals/core/client/gui/CraftingJobGuiData.class
  org/cyclops/integratedterminals/client/gui/container/ContainerScreenTerminalCraftingJobs*.class
  org/cyclops/integratedterminals/inventory/container/ContainerTerminalCraftingJobs*.class
  org/cyclops/integratedterminals/item/ItemTerminalPortable.class, ItemTerminalStoragePortable.class, ItemTerminalCraftingJobPortable*.class
  org/cyclops/integratedterminals/network/packet/OpenCraftingJobsItemGuiPacket.class, OpenCraftingJobsPlanItemGuiPacket*.class,
    CancelCraftingJobItemPacket.class, OpenCraftingJobsPlanGuiPacket.class
  and the files of the new item: its texture, model, recipe, the English names, and the block atlas list.

Source: https://github.com/CyclopsMC/IntegratedTerminals at tag 1.21.1-1.11.3 (MIT license), plus the
changes on the pack/atm10-to-the-sky branch of the fork. To go back, restore the official jar.
