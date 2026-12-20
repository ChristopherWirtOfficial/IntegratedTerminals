package org.cyclops.integratedterminals.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.cyclops.cyclopscore.inventory.ItemLocation;
import org.cyclops.integrateddynamics.api.network.INetwork;
import org.cyclops.integratedterminals.inventory.container.ContainerTerminalCraftingJobsItem;
import org.cyclops.cyclopscore.helper.MinecraftHelpers;
import org.cyclops.integrateddynamics.api.part.PartPos;
import org.cyclops.integrateddynamics.core.helper.NetworkHelpers;
import org.cyclops.integrateddynamics.part.PartTypeConnectorOmniDirectional;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * A portable crafting job terminal.
 * @author rubensworks
 */
public class ItemTerminalCraftingJobPortable extends ItemTerminalPortable {

    public ItemTerminalCraftingJobPortable(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public MenuProvider getContainer(Level world, Player player, ItemLocation itemLocation) {
        return new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return itemLocation.getItemStack(player).getHoverName();
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player playerEntity) {
                return new ContainerTerminalCraftingJobsItem(id, playerInventory, itemLocation);
            }

            @Override
            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                // Keep the mouse where it is when returning from a crafting plan to the overview
                return false;
            }
        };
    }

    @Override
    public Class<? extends AbstractContainerMenu> getContainerClass(Level world, Player player, ItemStack itemStack) {
        return ContainerTerminalCraftingJobsItem.class;
    }

    /**
     * Get the network that a player can access via a portable crafting job terminal.
     * @param player A player.
     * @param itemLocation The location of the terminal in the player's inventory, which may come from the client.
     * @return The network, or empty if the player has no such terminal at that location,
     *         or if its network is not linked, not loaded, or does not exist anymore.
     *         This is always empty on the client.
     */
    public static Optional<INetwork> getNetwork(Player player, ItemLocation itemLocation) {
        return isAt(player, itemLocation) ? getLoadedNetwork(itemLocation.getItemStack(player)) : Optional.empty();
    }

    @Override
    protected Optional<INetwork> findNetwork(ItemStack itemStack) {
        return getLoadedNetwork(itemStack);
    }

    /**
     * Find the network of a terminal via the connectors of its group whose chunks are loaded.
     * Connectors in other chunks are skipped: looking there would load their chunk, and with it the network,
     * every time the open gui updates, while nothing else keeps it loaded.
     * @param itemStack A terminal.
     * @return The network, or empty if it can not be found among loaded chunks. Always empty on the client.
     */
    public static Optional<INetwork> getLoadedNetwork(ItemStack itemStack) {
        int groupId = getGroupId(itemStack);
        if (groupId < 0 || MinecraftHelpers.isClientSideThread()) {
            return Optional.empty();
        }
        for (PartPos pos : PartTypeConnectorOmniDirectional.LOADED_GROUPS.getPositions(groupId)) {
            Level level = pos.getPos().getLevel(true);
            if (level != null && level.isLoaded(pos.getPos().getBlockPos())) {
                Optional<INetwork> network = NetworkHelpers.getNetwork(pos);
                if (network.isPresent()) {
                    return network;
                }
            }
        }
        return Optional.empty();
    }

    /**
     * @param player A player.
     * @param itemLocation A location in the player's inventory.
     * @return If there is a portable crafting job terminal at the given location.
     */
    public static boolean isAt(Player player, ItemLocation itemLocation) {
        ItemStack itemStack = itemLocation.getItemStack(player);
        return itemStack != null && itemStack.getItem() instanceof ItemTerminalCraftingJobPortable;
    }

    /**
     * Check if a gui that was opened with a portable crafting job terminal can remain open.
     * If the network became unavailable, the player is told why the gui closes.
     * @param player A player.
     * @param itemLocation The location of the terminal in the player's inventory.
     * @return If the gui can remain open.
     */
    public static boolean canKeepOpen(Player player, ItemLocation itemLocation) {
        if (!isAt(player, itemLocation)) {
            return false;
        }
        if (!player.level().isClientSide() && getNetwork(player, itemLocation).isEmpty()) {
            player.displayClientMessage(Component.translatable("item.integratedterminals.terminal_storage_portable.status.invalid_network"), true);
            return false;
        }
        return true;
    }
}
