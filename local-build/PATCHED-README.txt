This is Integrated Terminals 1.21.1-neoforge-1.11.3 with a local patch. It is not an official build.

What changed: the client-side storage terminal tab no longer rebuilds its whole ingredient list for
every storage change packet while a slot is selected. With many crafting options (for example an
Attuned Crafting Interface on a crafting table in a large modpack) that froze the client.
Crafting option outputs are also cached between storage changes.

Changed or added classes (everything else is byte-for-byte the official 1.11.3 jar):
  org/cyclops/integratedterminals/core/terminalstorage/TerminalStorageTabIngredientComponentClient*.class
  org/cyclops/integratedterminals/core/terminalstorage/TerminalStorageIngredientViews.class

Source: https://github.com/CyclopsMC/IntegratedTerminals at tag 1.21.1-1.11.3 (MIT license), plus the
patch kept next to the local source checkout. To go back, restore the official jar.
