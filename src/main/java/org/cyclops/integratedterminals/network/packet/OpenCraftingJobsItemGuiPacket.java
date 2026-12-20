package org.cyclops.integratedterminals.network.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.cyclops.cyclopscore.inventory.ItemLocation;
import org.cyclops.cyclopscore.network.CodecField;
import org.cyclops.cyclopscore.network.PacketCodec;
import org.cyclops.integratedterminals.IntegratedTerminals;
import org.cyclops.integratedterminals.Reference;
import org.cyclops.integratedterminals.item.ItemTerminalCraftingJobPortable;

/**
 * Packet for opening the crafting jobs overview gui of a portable crafting job terminal.
 * @author rubensworks
 *
 */
public class OpenCraftingJobsItemGuiPacket extends PacketCodec<OpenCraftingJobsItemGuiPacket> {

    public static final Type<OpenCraftingJobsItemGuiPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(Reference.MOD_ID, "open_crafting_jobs_item_gui"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenCraftingJobsItemGuiPacket> CODEC = getCodec(OpenCraftingJobsItemGuiPacket::new);

    @CodecField
    private ItemLocation itemLocation;

    public OpenCraftingJobsItemGuiPacket() {
        super(ID);
    }

    public OpenCraftingJobsItemGuiPacket(ItemLocation itemLocation) {
        super(ID);
        this.itemLocation = itemLocation;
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
        if (itemLocation.getItemStack(player).getItem() instanceof ItemTerminalCraftingJobPortable item) {
            item.openGuiForItemIndex(world, player, itemLocation);
        }
    }

    public static void send(ItemLocation itemLocation) {
        IntegratedTerminals._instance.getPacketHandler().sendToServer(new OpenCraftingJobsItemGuiPacket(itemLocation));
    }

}
