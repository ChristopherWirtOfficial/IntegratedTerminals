package org.cyclops.integratedterminals.inventory.container;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.cyclops.cyclopscore.inventory.ItemLocation;
import org.cyclops.integrateddynamics.api.network.INetwork;
import org.cyclops.integratedterminals.IntegratedTerminals;
import org.cyclops.integratedterminals.RegistryEntries;
import org.cyclops.integratedterminals.core.client.gui.CraftingJobGuiData;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.HandlerWrappedTerminalCraftingPlan;
import org.cyclops.integratedterminals.item.ItemTerminalCraftingJobPortable;
import org.cyclops.integratedterminals.network.packet.CancelCraftingJobItemPacket;
import org.cyclops.integratedterminals.network.packet.OpenCraftingJobsPlanItemGuiPacket;
import org.cyclops.integratedterminals.part.PartTypes;

import java.util.Optional;

/**
 * Container for the crafting jobs overview gui that is opened with a portable crafting job terminal.
 * @author rubensworks
 */
public class ContainerTerminalCraftingJobsItem extends ContainerTerminalCraftingJobs {

    private final ItemLocation itemLocation;

    public ContainerTerminalCraftingJobsItem(int id, Inventory playerInventory, RegistryFriendlyByteBuf packetBuffer) {
        this(id, playerInventory, ItemLocation.readFromPacketBuffer(packetBuffer));
    }

    public ContainerTerminalCraftingJobsItem(int id, Inventory playerInventory, ItemLocation itemLocation) {
        super(RegistryEntries.CONTAINER_PART_TERMINAL_CRAFTING_JOBS_ITEM.get(), id, playerInventory,
                Optional.empty(), Optional.empty(), PartTypes.TERMINAL_CRAFTING_JOB);
        this.itemLocation = itemLocation;
    }

    @Override
    public Optional<INetwork> getNetwork() {
        // Determined each time, as the network can be unloaded or rebuilt while the player is far away from it
        return ItemTerminalCraftingJobPortable.getNetwork(player, itemLocation);
    }

    @Override
    public void sendOpenPlan(HandlerWrappedTerminalCraftingPlan craftingPlan) {
        IntegratedTerminals._instance.getPacketHandler().sendToServer(
                new OpenCraftingJobsPlanItemGuiPacket(itemLocation, getGuiData(craftingPlan)));
    }

    @Override
    public void sendCancelJob(HandlerWrappedTerminalCraftingPlan craftingPlan) {
        IntegratedTerminals._instance.getPacketHandler().sendToServer(
                new CancelCraftingJobItemPacket(itemLocation, getGuiData(craftingPlan)));
    }

    protected CraftingJobGuiData getGuiData(HandlerWrappedTerminalCraftingPlan craftingPlan) {
        return new CraftingJobGuiData(null, null, getChannel(), craftingPlan.getHandler(),
                craftingPlan.getCraftingPlanFlat().getId());
    }

    @Override
    public boolean stillValid(Player playerIn) {
        return ItemTerminalCraftingJobPortable.canKeepOpen(playerIn, itemLocation);
    }

}
