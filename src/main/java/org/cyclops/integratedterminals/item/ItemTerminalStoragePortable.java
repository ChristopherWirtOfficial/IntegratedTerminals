package org.cyclops.integratedterminals.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.cyclops.cyclopscore.datastructure.Wrapper;
import org.cyclops.cyclopscore.inventory.ItemLocation;
import org.cyclops.cyclopscore.inventory.container.NamedContainerProviderItem;
import org.cyclops.cyclopscore.persist.IDirtyMarkListener;
import org.cyclops.integrateddynamics.RegistryEntries;
import org.cyclops.integratedterminals.api.terminalstorage.ITerminalStorageTabCommon;
import org.cyclops.integratedterminals.inventory.container.ContainerTerminalStorageItem;
import org.cyclops.integratedterminals.inventory.container.TerminalStorageState;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A portable storage terminal.
 * @author rubensworks
 */
public class ItemTerminalStoragePortable extends ItemTerminalPortable {

    public ItemTerminalStoragePortable(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public MenuProvider getContainer(Level world, Player playerEntity, ItemLocation itemLocation) {
        return new NamedContainerProviderItem(itemLocation, itemLocation.getItemStack(playerEntity).getHoverName(),
                (id, playerInventory, itemLocation1) -> new ContainerTerminalStorageItem(id, playerInventory, itemLocation1, Optional.empty(),
                        getTerminalStorageState(itemLocation.getItemStack(playerEntity), playerEntity, itemLocation1)));
    }

    @Override
    public Class<? extends AbstractContainerMenu> getContainerClass(Level world, Player playerEntity, ItemStack itemStack) {
        return ContainerTerminalStorageItem.class;
    }

    @Override
    public void writeExtraGuiData(FriendlyByteBuf packetBuffer, Level world, ServerPlayer player, ItemLocation itemLocation) {
        super.writeExtraGuiData(packetBuffer, world, player, itemLocation);
        packetBuffer.writeBoolean(false);
        getTerminalStorageState(itemLocation.getItemStack(player), player, itemLocation).writeToPacketBuffer(packetBuffer);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flagIn) {
        super.appendHoverText(stack, context, tooltip, flagIn);
        if (isEnderUpgraded(stack)) {
            tooltip.add(Component.translatable("item.integratedterminals.terminal_storage_portable.ender_upgraded")
                    .withStyle(ChatFormatting.DARK_PURPLE));
        }
    }

    public static boolean isEnderUpgraded(ItemStack itemStack) {
        return Objects.requireNonNullElse(itemStack.get(org.cyclops.integratedterminals.RegistryEntries.COMPONENT_ENDER_UPGRADED), false);
    }

    public static void setEnderUpgraded(ItemStack itemStack, boolean enderUpgraded) {
        itemStack.set(org.cyclops.integratedterminals.RegistryEntries.COMPONENT_ENDER_UPGRADED, enderUpgraded);
    }

    public static ITerminalStorageTabCommon.IVariableInventory getVariableInventory(ItemStack itemStack) {
        // Navigate to relevant tag in item
        CompoundTag tagInventories = itemStack.get(org.cyclops.integratedterminals.RegistryEntries.COMPONENT_TERMINAL_STORAGE_INVENTORIES);
        if (tagInventories == null) {
            tagInventories = new CompoundTag();
        } else {
            tagInventories.copy();
        }

        CompoundTag finalTagInventories = tagInventories;
        return new ITerminalStorageTabCommon.IVariableInventory() {
            @Override
            public NonNullList<ItemStack> getNamedInventory(String name, HolderLookup.Provider holderLookupProvider) {
                CompoundTag tag = finalTagInventories.getCompound(name);
                NonNullList<ItemStack> list = NonNullList.withSize(tag.getInt("itemCount"), ItemStack.EMPTY);
                ContainerHelper.loadAllItems(tag, list, holderLookupProvider);
                return list;
            }

            @Override
            public void setNamedInventory(String name, NonNullList<ItemStack> inventory, HolderLookup.Provider holderLookupProvider) {
                CompoundTag tag = new CompoundTag();
                tag.putString("tabName", name);
                tag.putInt("itemCount", inventory.size());
                ContainerHelper.saveAllItems(tag, inventory, holderLookupProvider);
                finalTagInventories.put(name, tag);
                itemStack.set(org.cyclops.integratedterminals.RegistryEntries.COMPONENT_TERMINAL_STORAGE_INVENTORIES, finalTagInventories.copy());
            }
        };
    }

    public static TerminalStorageState getTerminalStorageState(ItemStack itemStack, Player player, ItemLocation itemLocation) {
        // Navigate to relevant tag in item
        CompoundTag tagStates = itemStack.get(org.cyclops.integratedterminals.RegistryEntries.COMPONENT_TERMINAL_STORAGE_STATE);
        if (tagStates == null) {
            tagStates = new CompoundTag();
        } else {
            tagStates = tagStates.copy();
        }
        String playerKey = player.getUUID().toString();

        // Construct item dirty mark listener
        Wrapper<TerminalStorageState> stateWrapped = new Wrapper<>();
        CompoundTag finalTagStates = tagStates;
        IDirtyMarkListener dirtyMarkListener = () -> {
            // The tag may be updated or newly set, so we set it again in the item's tag
            finalTagStates.put(playerKey, stateWrapped.get().getTag());
            itemStack.set(org.cyclops.integratedterminals.RegistryEntries.COMPONENT_TERMINAL_STORAGE_STATE, finalTagStates.copy());
        };

        // Instantiate storage state from NBT
        if (!tagStates.contains(playerKey, Tag.TAG_COMPOUND)) {
            TerminalStorageState state = TerminalStorageState.getPlayerDefault(player, dirtyMarkListener);
            stateWrapped.set(state);
            tagStates.put(playerKey, state.getTag());
            return state;
        } else {
            TerminalStorageState state = new TerminalStorageState(tagStates.getCompound(playerKey), dirtyMarkListener);
            stateWrapped.set(state);
            return state;
        }
    }
}
