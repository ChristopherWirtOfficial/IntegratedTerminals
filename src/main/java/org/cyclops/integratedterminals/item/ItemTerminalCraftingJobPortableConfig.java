package org.cyclops.integratedterminals.item;

import net.minecraft.world.item.Item;
import org.cyclops.cyclopscore.config.extendedconfig.ItemConfig;
import org.cyclops.integratedterminals.IntegratedTerminals;

/**
 * Config for the portable crafting job terminal.
 * @author rubensworks
 */
public class ItemTerminalCraftingJobPortableConfig extends ItemConfig {

    public ItemTerminalCraftingJobPortableConfig() {
        super(
                IntegratedTerminals._instance,
                "terminal_crafting_job_portable",
                eConfig -> new ItemTerminalCraftingJobPortable(new Item.Properties())
        );
    }

}
