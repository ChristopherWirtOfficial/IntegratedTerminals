package org.cyclops.integratedterminals.inventory.container;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.Level;
import org.cyclops.cyclopscore.helper.BlockEntityHelpers;
import org.cyclops.cyclopscore.helper.ValueNotifierHelpers;
import org.cyclops.cyclopscore.inventory.container.InventoryContainer;
import org.cyclops.integrateddynamics.api.network.INetwork;
import org.cyclops.integratedterminals.GeneralConfig;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.CraftingJobStartException;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.ITerminalCraftingPlan;
import org.cyclops.integratedterminals.core.client.gui.CraftingOptionGuiData;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.HandlerWrappedTerminalCraftingOption;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * A container for previewing a crafting plan.
 * @author rubensworks
 */
public abstract class ContainerTerminalStorageCraftingPlanBase<L> extends InventoryContainer {

    public static final String BUTTON_START = "start";
    private static final ExecutorService WORKER_POOL = Executors.newFixedThreadPool(GeneralConfig.craftingPlannerThreads);

    private static final String NBT_AMOUNT = "amount";
    private static final String NBT_REQUEST = "request";

    private volatile CraftingOptionGuiData craftingOptionGuiData;
    private final int craftingPlanNotifierId;
    private final int craftingPlanFlatNotifierId;
    private final int notifyOnCompletionValueId;
    private final int amountRequestValueId;
    private final int amountAnsweredValueId;
    private final Level world;

    private boolean calculatedCraftingPlan;
    private ITerminalCraftingPlan craftingPlan;
    // The number of the last request for a plan with another amount, to recognize answers that came too late.
    private volatile int amountRequest;

    public ContainerTerminalStorageCraftingPlanBase(@Nullable MenuType<?> type, int id, Inventory playerInventory,
                                                    CraftingOptionGuiData craftingOptionGuiData) {
        super(type, id, playerInventory, new SimpleContainer());

        this.craftingOptionGuiData = craftingOptionGuiData;
        this.craftingPlanNotifierId = getNextValueId();
        this.craftingPlanFlatNotifierId = getNextValueId();
        this.notifyOnCompletionValueId = getNextValueId();
        this.amountRequestValueId = getNextValueId();
        this.amountAnsweredValueId = getNextValueId();
        this.world = playerInventory.player.level();

        putButtonAction(BUTTON_START, (buttonId, container) -> startCraftingJob());
    }

    public abstract Optional<INetwork> getNetwork();

    public Level getWorld() {
        return world;
    }

    public CraftingOptionGuiData getCraftingOptionGuiData() {
        return craftingOptionGuiData;
    }

    public int getNotifyOnCompletionValueId() {
        return notifyOnCompletionValueId;
    }

    /**
     * @return If the player wants to be notified once the crafting job is completed.
     *         Disabled by default.
     */
    public boolean isNotifyOnCompletion() {
        return ValueNotifierHelpers.getValueBoolean(this, notifyOnCompletionValueId);
    }

    public void setNotifyOnCompletion(boolean notifyOnCompletion) {
        ValueNotifierHelpers.setValue(this, notifyOnCompletionValueId, notifyOnCompletion);
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();

        // Calculate crafting plan on server
        if (!player.level().isClientSide && !calculatedCraftingPlan) {
            this.calculatedCraftingPlan = true;
            updateCraftingPlan();
        }
    }

    @Override
    public void onUpdate(int valueId, CompoundTag value) {
        super.onUpdate(valueId, value);
        if (valueId == this.amountRequestValueId && !player.level().isClientSide()) {
            onAmountRequested(value.getInt(NBT_AMOUNT), value.getInt(NBT_REQUEST));
        }
    }

    /**
     * Ask the server for a crafting plan for another amount.
     * The current plan remains shown until the new plan arrives, see {@link #isAmountAnswered()}.
     * @param amount The new amount, at least one.
     */
    public void requestAmount(int amount) {
        amount = Math.max(1, amount);
        if (amount != this.craftingOptionGuiData.getAmount()) {
            this.craftingOptionGuiData = this.craftingOptionGuiData.copyWithAmount(amount);
            CompoundTag tag = new CompoundTag();
            tag.putInt(NBT_AMOUNT, amount);
            tag.putInt(NBT_REQUEST, ++this.amountRequest);
            setValue(this.amountRequestValueId, tag);
        }
    }

    /**
     * @return If the plan that the server last sent is the plan for the amount that was last requested.
     */
    public boolean isAmountAnswered() {
        return ValueNotifierHelpers.getValueInt(this, this.amountAnsweredValueId) == this.amountRequest;
    }

    public int getAmountAnsweredValueId() {
        return amountAnsweredValueId;
    }

    protected void onAmountRequested(int amount, int request) {
        this.craftingOptionGuiData = this.craftingOptionGuiData.copyWithAmount(Math.max(1, amount));
        this.amountRequest = request;
        // The plan for the previous amount must not be started anymore
        this.craftingPlan = null;
        if (this.calculatedCraftingPlan) {
            updateCraftingPlan();
        }
    }

    public int getCraftingPlanNotifierId() {
        return craftingPlanNotifierId;
    }

    public int getCraftingPlanFlatNotifierId() {
        return craftingPlanFlatNotifierId;
    }

    protected void updateCraftingPlan() {
        HandlerWrappedTerminalCraftingOption craftingOptionWrapper = this.craftingOptionGuiData.getCraftingOption();
        getNetwork().ifPresent(network -> {
            if (GeneralConfig.craftingPlannerEnableMultithreading) {
                WORKER_POOL.execute(() -> {
                    BlockEntityHelpers.UNSAFE_BLOCK_ENTITY_GETTER = true;
                    this.updateCraftingPlanJob(craftingOptionWrapper, network);
                    BlockEntityHelpers.UNSAFE_BLOCK_ENTITY_GETTER = false;
                });
            } else {
                this.updateCraftingPlanJob(craftingOptionWrapper, network);
            }
        });
    }

    protected void updateCraftingPlanJob(HandlerWrappedTerminalCraftingOption craftingOptionWrapper, INetwork network) {
        int request = this.amountRequest;
        CraftingOptionGuiData data = this.craftingOptionGuiData;
        ITerminalCraftingPlan craftingPlan = craftingOptionWrapper.getHandler().calculateCraftingPlan(network,
                data.getChannel(), craftingOptionWrapper.getCraftingOption(), data.getAmount());
        // Another amount may have been requested while this plan was being calculated
        if (request == this.amountRequest) {
            this.setCraftingPlan(craftingPlan);
            ValueNotifierHelpers.setValue(this, this.amountAnsweredValueId, request);
        }
    }

    protected void setCraftingPlan(ITerminalCraftingPlan craftingPlan) {
        this.craftingPlan = craftingPlan;
        if (!ContainerTerminalCraftingJobsPlan.isPlanTooLarge(this.craftingPlan)) {
            setValue(this.craftingPlanNotifierId, this.craftingOptionGuiData.getCraftingOption().getHandler().serializeCraftingPlan(player.level().registryAccess(), this.craftingPlan));
        } else {
            // An empty value tells the client to drop the plan of the previous amount
            setValue(this.craftingPlanNotifierId, new CompoundTag());
        }
        setValue(this.craftingPlanFlatNotifierId, this.craftingOptionGuiData.getCraftingOption().getHandler().serializeCraftingPlanFlat(player.level().registryAccess(), this.craftingPlan.flatten()));
    }

    @Override
    protected int getSizeInventory() {
        return 0;
    }

    @Override
    public boolean stillValid(Player playerIn) {
        return true;
    }

    private void startCraftingJob() {
        if (!getWorld().isClientSide()) {
            // Start the crafting job
            if (craftingPlan != null) {
                getNetwork().ifPresent(network -> {
                    try {
                        craftingOptionGuiData.getCraftingOption().getHandler()
                                .startCraftingJob(network, craftingOptionGuiData.getChannel(), craftingPlan, (ServerPlayer) player, isNotifyOnCompletion());

                        // Re-open terminal gui
                        craftingOptionGuiData.getLocation()
                                .openContainerFromServer(craftingOptionGuiData, getWorld(), (ServerPlayer) player);
                    } catch (CraftingJobStartException e) {
                        // If the job could not be started, display the error in the plan
                        craftingPlan.setError(e.getUnlocalizedError());
                        this.setCraftingPlan(craftingPlan);
                    }
                });
            }
        }
    }

}
