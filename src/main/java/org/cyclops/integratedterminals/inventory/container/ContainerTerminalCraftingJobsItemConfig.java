package org.cyclops.integratedterminals.inventory.container;

import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.flag.FeatureFlags;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.cyclops.cyclopscore.client.gui.ScreenFactorySafe;
import org.cyclops.cyclopscore.config.extendedconfig.GuiConfig;
import org.cyclops.cyclopscore.inventory.container.ContainerTypeData;
import org.cyclops.integratedterminals.IntegratedTerminals;
import org.cyclops.integratedterminals.client.gui.container.ContainerScreenTerminalCraftingJobs;

/**
 * Config for {@link ContainerTerminalCraftingJobsItem}.
 * @author rubensworks
 */
public class ContainerTerminalCraftingJobsItemConfig extends GuiConfig<ContainerTerminalCraftingJobsItem> {

    public ContainerTerminalCraftingJobsItemConfig() {
        super(IntegratedTerminals._instance,
                "part_terminal_crafting_jobs_item",
                eConfig -> new ContainerTypeData<>(ContainerTerminalCraftingJobsItem::new, FeatureFlags.VANILLA_SET));
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public <U extends Screen & MenuAccess<ContainerTerminalCraftingJobsItem>> MenuScreens.ScreenConstructor<ContainerTerminalCraftingJobsItem, U> getScreenFactory() {
        return new ScreenFactorySafe<ContainerTerminalCraftingJobsItem, U, ContainerScreenTerminalCraftingJobs<ContainerTerminalCraftingJobsItem>>(ContainerScreenTerminalCraftingJobs::new);
    }

}
