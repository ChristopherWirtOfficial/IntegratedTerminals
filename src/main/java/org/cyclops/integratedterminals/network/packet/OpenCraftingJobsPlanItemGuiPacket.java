package org.cyclops.integratedterminals.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.Level;
import org.cyclops.cyclopscore.inventory.ItemLocation;
import org.cyclops.cyclopscore.network.CodecField;
import org.cyclops.cyclopscore.network.PacketCodec;
import org.cyclops.integratedterminals.Reference;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.ITerminalStorageTabIngredientCraftingHandler;
import org.cyclops.integratedterminals.core.client.gui.CraftingJobGuiData;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.TerminalStorageTabIngredientCraftingHandlers;
import org.cyclops.integratedterminals.inventory.container.ContainerTerminalCraftingJobsPlanItem;
import org.cyclops.integratedterminals.item.ItemTerminalCraftingJobPortable;

/**
 * Packet for opening a live crafting plan gui via a portable crafting job terminal.
 * @author rubensworks
 *
 */
public class OpenCraftingJobsPlanItemGuiPacket extends PacketCodec<OpenCraftingJobsPlanItemGuiPacket> {

    public static final Type<OpenCraftingJobsPlanItemGuiPacket> ID = new Type<>(ResourceLocation.fromNamespaceAndPath(Reference.MOD_ID, "open_crafting_jobs_plan_item_gui"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenCraftingJobsPlanItemGuiPacket> CODEC = getCodec(OpenCraftingJobsPlanItemGuiPacket::new);

    @CodecField
    private ItemLocation itemLocation;
    @CodecField
    private int channel;
    @CodecField
    private String craftingPlanHandler;
    @CodecField
    private CompoundTag craftingJobId;

    public OpenCraftingJobsPlanItemGuiPacket() {
        super(ID);
    }

    public OpenCraftingJobsPlanItemGuiPacket(ItemLocation itemLocation, CraftingJobGuiData craftingPlanGuiData) {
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
        // The player must have a terminal, and be told so if its network is gone
        if (!ItemTerminalCraftingJobPortable.canKeepOpen(player, itemLocation)) {
            return;
        }

        // Create common data holder
        ITerminalStorageTabIngredientCraftingHandler handler = getHandler();
        CraftingJobGuiData craftingJobGuiData = new CraftingJobGuiData(null, null, channel, handler,
                handler.deserializeCraftingJobId(craftingJobId.get("id")));

        // Create temporary container provider
        MenuProvider containerProvider = new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.literal("");
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player playerEntity) {
                return new ContainerTerminalCraftingJobsPlanItem(id, playerInventory, itemLocation, craftingJobGuiData);
            }

            @Override
            public boolean shouldTriggerClientSideContainerClosingOnOpen() {
                return false;
            }
        };

        // Trigger gui opening
        player.openMenu(containerProvider, packetBuffer -> {
            ItemLocation.writeToPacketBuffer(packetBuffer, itemLocation);
            craftingJobGuiData.writeToPacketBuffer(packetBuffer);
        });
    }

    protected ITerminalStorageTabIngredientCraftingHandler getHandler() {
        return TerminalStorageTabIngredientCraftingHandlers.REGISTRY.getHandler(
                ResourceLocation.parse(this.craftingPlanHandler));
    }

}
