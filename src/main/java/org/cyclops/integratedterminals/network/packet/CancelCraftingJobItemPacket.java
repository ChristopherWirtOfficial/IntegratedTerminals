package org.cyclops.integratedterminals.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.cyclops.cyclopscore.inventory.ItemLocation;
import org.cyclops.cyclopscore.network.CodecField;
import org.cyclops.cyclopscore.network.PacketCodec;
import org.cyclops.integratedterminals.Reference;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.ITerminalStorageTabIngredientCraftingHandler;
import org.cyclops.integratedterminals.core.client.gui.CraftingJobGuiData;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.TerminalStorageTabIngredientCraftingHandlers;
import org.cyclops.integratedterminals.item.ItemTerminalCraftingJobPortable;

/**
 * Packet for cancelling a crafting job via a portable crafting job terminal.
 * @author rubensworks
 *
 */
public class CancelCraftingJobItemPacket extends PacketCodec<CancelCraftingJobItemPacket> {

    public static final Type<CancelCraftingJobItemPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(Reference.MOD_ID, "cancel_crafting_job_item"));
    public static final StreamCodec<RegistryFriendlyByteBuf, CancelCraftingJobItemPacket> CODEC = getCodec(CancelCraftingJobItemPacket::new);

    @CodecField
    private ItemLocation itemLocation;
    @CodecField
    private int channel;
    @CodecField
    private String craftingPlanHandler;
    @CodecField
    private CompoundTag craftingJobId;

    public CancelCraftingJobItemPacket() {
        super(ID);
    }

    public CancelCraftingJobItemPacket(ItemLocation itemLocation, CraftingJobGuiData craftingPlanGuiData) {
        super(ID);
        this.itemLocation = itemLocation;
        this.channel = craftingPlanGuiData.getChannel();
        this.craftingPlanHandler = craftingPlanGuiData.getHandler().getId().toString();
        this.craftingJobId = new CompoundTag();
        this.craftingJobId.put("id", craftingPlanGuiData.getHandler().serializeCraftingJobId(craftingPlanGuiData.getCraftingJob()));
    }

    @Override
    public boolean isAsync() {
        return false;
    }

    @Override
    public void actionClient(Level world, Player player) {

    }

    @Override
    public void actionServer(Level world, ServerPlayer player) {
        // The player must have a terminal that is linked to the network of the job
        ItemTerminalCraftingJobPortable.getNetwork(player, itemLocation)
                .ifPresent(network -> {
                    ITerminalStorageTabIngredientCraftingHandler handler = getHandler();
                    handler.cancelCraftingJob(network, channel, handler.deserializeCraftingJobId(this.craftingJobId.get("id")));
                });
    }

    protected ITerminalStorageTabIngredientCraftingHandler getHandler() {
        return TerminalStorageTabIngredientCraftingHandlers.REGISTRY.getHandler(
                ResourceLocation.parse(this.craftingPlanHandler));
    }

}
