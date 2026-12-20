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
import org.cyclops.integratedterminals.client.gui.container.ContainerScreenTerminalCraftingJobsPlan;

/**
 * Config for {@link ContainerTerminalCraftingJobsPlanItem}.
 * @author rubensworks
 */
public class ContainerTerminalCraftingJobsPlanItemConfig extends GuiConfig<ContainerTerminalCraftingJobsPlanItem> {

    public ContainerTerminalCraftingJobsPlanItemConfig() {
        super(IntegratedTerminals._instance,
                "part_terminal_crafting_jobs_plan_item",
                eConfig -> new ContainerTypeData<>(ContainerTerminalCraftingJobsPlanItem::new, FeatureFlags.VANILLA_SET));
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public <U extends Screen & MenuAccess<ContainerTerminalCraftingJobsPlanItem>> MenuScreens.ScreenConstructor<ContainerTerminalCraftingJobsPlanItem, U> getScreenFactory() {
        return new ScreenFactorySafe<ContainerTerminalCraftingJobsPlanItem, U, ContainerScreenTerminalCraftingJobsPlan<ContainerTerminalCraftingJobsPlanItem>>(ContainerScreenTerminalCraftingJobsPlan::new);
    }

}
