package org.cyclops.integratedterminals.item;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.cyclops.cyclopscore.inventory.ItemLocation;
import org.cyclops.cyclopscore.item.ItemGui;
import org.cyclops.integrateddynamics.RegistryEntries;
import org.cyclops.integrateddynamics.api.network.INetwork;
import org.cyclops.integrateddynamics.api.part.PartPos;
import org.cyclops.integrateddynamics.block.BlockCable;
import org.cyclops.integrateddynamics.core.block.BlockRayTraceResultComponent;
import org.cyclops.integrateddynamics.core.helper.L10NValues;
import org.cyclops.integrateddynamics.core.helper.PartHelpers;
import org.cyclops.integrateddynamics.core.part.PartTypes;
import org.cyclops.integrateddynamics.part.PartTypeConnectorOmniDirectional;
import org.cyclops.integratedterminals.inventory.container.ContainerTerminalStorageItem;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A terminal that is carried around, and that is linked to a network via an omni-directional connector.
 * @author rubensworks
 */
public abstract class ItemTerminalPortable extends ItemGui {

    protected ItemTerminalPortable(Properties properties) {
        super(properties);
    }

    @Override
    public void openGuiForItemIndex(Level world, ServerPlayer player, ItemLocation itemLocation) {
        if (world.isClientSide()) {
            super.openGuiForItemIndex(world, player, itemLocation);
        } else {
            ItemStack itemStack = itemLocation.getItemStack(player);
            int groupId = getGroupId(itemStack);
            if (groupId >= 0) {
                Optional<INetwork> network = findNetwork(itemStack);
                if (network.isPresent()) {
                    super.openGuiForItemIndex(world, player, itemLocation);
                } else {
                    player.displayClientMessage(Component.translatable("item.integratedterminals.terminal_storage_portable.status.invalid_network"), true);
                }
            } else {
                player.displayClientMessage(Component.translatable("item.integratedterminals.terminal_storage_portable.status.no_network"), true);
            }
        }
    }

    /**
     * @param itemStack A terminal.
     * @return The network the terminal is linked to, if it can be found. Always empty on the client.
     */
    protected Optional<INetwork> findNetwork(ItemStack itemStack) {
        return ContainerTerminalStorageItem.getNetworkFromItem(itemStack);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (!context.getLevel().isClientSide() && context.getPlayer() != null) {
            BlockState blockState = context.getLevel().getBlockState(context.getClickedPos());
            if (blockState.getBlock() == RegistryEntries.BLOCK_CABLE.get()) {
                BlockRayTraceResultComponent rayTraceResult = ((BlockCable) blockState.getBlock()).getSelectedShape(blockState, context.getLevel(), context.getClickedPos(), CollisionContext.of(context.getPlayer()))
                        .rayTrace(context.getClickedPos(), context.getPlayer());
                if(rayTraceResult != null) {
                    Direction partDirection = rayTraceResult.getComponent().getRaytraceDirection();
                    PartPos partPos = PartPos.of(context.getLevel(), context.getClickedPos(), partDirection);
                    PartHelpers.PartStateHolder<?, ?> partStateHolder = PartHelpers.getPart(partPos);
                    if (partStateHolder != null && partStateHolder.getPart() == PartTypes.CONNECTOR_OMNI) {
                        PartTypeConnectorOmniDirectional.State state = (PartTypeConnectorOmniDirectional.State) partStateHolder.getState();
                        setGroupId(stack, state.getGroupId());
                        context.getPlayer().displayClientMessage(Component.translatable("item.integratedterminals.terminal_storage_portable.status.linked"), true);
                        return InteractionResult.SUCCESS;
                    }
                }
            }
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return oldStack == null || newStack == null || oldStack.getItem() != newStack.getItem();
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flagIn) {
        super.appendHoverText(stack, context, tooltip, flagIn);
        int groupId = getGroupId(stack);
        if (groupId >= 0) {
            tooltip.add(Component.translatable(L10NValues.PART_TOOLTIP_MONODIRECTIONALCONNECTOR_GROUP, groupId));
        }
    }

    public static int getGroupId(ItemStack itemStack) {
        return Objects.requireNonNullElse(itemStack.get(RegistryEntries.DATACOMPONENT_OMNIDIRECTIONAL_GROUP), -1);
    }

    public static void setGroupId(ItemStack itemStack, int groupId) {
        itemStack.set(RegistryEntries.DATACOMPONENT_OMNIDIRECTIONAL_GROUP, groupId);
    }
}
