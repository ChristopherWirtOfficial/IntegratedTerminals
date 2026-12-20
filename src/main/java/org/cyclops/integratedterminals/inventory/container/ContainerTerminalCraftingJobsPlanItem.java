package org.cyclops.integratedterminals.inventory.container;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import org.cyclops.cyclopscore.inventory.ItemLocation;
import org.cyclops.integrateddynamics.api.network.INetwork;
import org.cyclops.integratedterminals.IntegratedTerminals;
import org.cyclops.integratedterminals.RegistryEntries;
import org.cyclops.integratedterminals.core.client.gui.CraftingJobGuiData;
import org.cyclops.integratedterminals.item.ItemTerminalCraftingJobPortable;
import org.cyclops.integratedterminals.network.packet.CancelCraftingJobItemPacket;
import org.cyclops.integratedterminals.network.packet.OpenCraftingJobsItemGuiPacket;
import org.cyclops.integratedterminals.part.PartTypes;

import java.util.Optional;

/**
 * A container for visualizing a live crafting plan that is opened with a portable crafting job terminal.
 * @author rubensworks
 */
public class ContainerTerminalCraftingJobsPlanItem extends ContainerTerminalCraftingJobsPlan {

    private final ItemLocation itemLocation;

    public ContainerTerminalCraftingJobsPlanItem(int id, Inventory playerInventory, RegistryFriendlyByteBuf packetBuffer) {
        this(id, playerInventory, ItemLocation.readFromPacketBuffer(packetBuffer),
                CraftingJobGuiData.readFromPacketBuffer(packetBuffer));
    }

    public ContainerTerminalCraftingJobsPlanItem(int id, Inventory playerInventory, ItemLocation itemLocation,
                                                 CraftingJobGuiData craftingJobGuiData) {
        super(RegistryEntries.CONTAINER_PART_TERMINAL_CRAFTING_JOBS_PLAN_ITEM.get(), id, playerInventory,
                Optional.empty(), Optional.empty(), PartTypes.TERMINAL_CRAFTING_JOB, craftingJobGuiData);
        this.itemLocation = itemLocation;
    }

    @Override
    protected Optional<INetwork> getNetwork() {
        return ItemTerminalCraftingJobPortable.getNetwork(player, itemLocation);
    }

    @Override
    public void sendOpenOverview() {
        OpenCraftingJobsItemGuiPacket.send(itemLocation);
    }

    @Override
    public void sendCancelJob() {
        IntegratedTerminals._instance.getPacketHandler().sendToServer(
                new CancelCraftingJobItemPacket(itemLocation, getCraftingJobGuiData()));
    }

    @Override
    public boolean stillValid(Player playerIn) {
        return ItemTerminalCraftingJobPortable.canKeepOpen(playerIn, itemLocation);
    }

}
