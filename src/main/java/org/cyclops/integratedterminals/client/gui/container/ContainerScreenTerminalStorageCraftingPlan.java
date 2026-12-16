package org.cyclops.integratedterminals.client.gui.container;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.cyclops.cyclopscore.client.gui.component.button.ButtonText;
import org.cyclops.cyclopscore.client.gui.component.input.WidgetNumberField;
import org.cyclops.integratedterminals.IntegratedTerminals;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.ITerminalCraftingPlan;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.ITerminalCraftingPlanFlat;
import org.cyclops.integratedterminals.client.gui.container.component.GuiCraftingPlan;
import org.cyclops.integratedterminals.client.gui.container.component.GuiCraftingPlanFlat;
import org.cyclops.integratedterminals.client.gui.container.component.GuiCraftingPlanToggler;
import org.cyclops.integratedterminals.client.gui.container.component.IGuiCraftingPlanView;
import org.cyclops.integratedterminals.core.client.gui.CraftingOptionGuiData;
import org.cyclops.integratedterminals.inventory.container.ContainerTerminalStorageCraftingPlanBase;
import org.cyclops.integratedterminals.network.packet.TerminalStorageIngredientOpenCraftingJobAmountGuiPacket;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;

/**
 * A gui for previewing a crafting plan.
 * @author rubensworks
 */
public class ContainerScreenTerminalStorageCraftingPlan<L, C extends ContainerTerminalStorageCraftingPlanBase<L>> extends ContainerScreenTerminalCraftingPlanBase<C> {

    // How long the amount must be left alone before a plan is requested for it
    private static final long AMOUNT_DELAY_MS = 350;

    private ITerminalCraftingPlan craftingPlan;
    private ITerminalCraftingPlanFlat craftingPlanFlat;
    // The plan of the amount that was shown before the current one, to mark what changed
    @Nullable
    private ITerminalCraftingPlanFlat craftingPlanFlatPrevious;
    // Kept so that its scroll position can be inherited after an update
    @Nullable
    private GuiCraftingPlanFlat guiCraftingPlanFlat;
    private ButtonText buttonConfirm;
    @Nullable
    private WidgetNumberField amountField;
    // The contents and focus of the amount field, as the field itself is replaced on each update
    @Nullable
    private String amountText;
    private boolean amountFocused;
    // When the amount was last changed, or zero if there is no change left to request a plan for
    private long amountChangedAt;
    // If the first plan has arrived, after which the chosen view is kept across updates
    private boolean planReceived;

    public ContainerScreenTerminalStorageCraftingPlan(C container, Inventory inventory, Component title) {
        super(container, inventory, title);
    }

    @Nullable
    @Override
    protected ITerminalCraftingPlan getCraftingPlan() {
        return this.craftingPlan;
    }

    @Nullable
    @Override
    protected ITerminalCraftingPlanFlat getCraftingPlanFlat() {
        return this.craftingPlanFlat;
    }

    @Override
    protected IGuiCraftingPlanView createTreeView() {
        return new GuiCraftingPlan(this, this.craftingPlan, leftPos, topPos, 9, 18, 10);
    }

    @Override
    protected IGuiCraftingPlanView createFlatView() {
        GuiCraftingPlanFlat previous = this.guiCraftingPlanFlat;
        this.guiCraftingPlanFlat = new GuiCraftingPlanFlat(this, this.craftingPlanFlat, this.craftingPlanFlatPrevious,
                leftPos, topPos, 9, 18, 10);
        if (previous != null) {
            this.guiCraftingPlanFlat.inheritVisualizationState(previous);
        }
        return this.guiCraftingPlanFlat;
    }

    @Override
    protected boolean isLive() {
        return false;
    }

    @Override
    protected String getEmptyMessage() {
        return "gui.integratedterminals.terminal_storage.step.crafting_plan_calculating";
    }

    @Override
    protected void onEscape() {
        returnToCraftingOptionAmount();
    }

    @Override
    public void init() {
        super.init();

        // From right to left: craft, back, amount. The notify checkbox follows the view buttons.
        int y = topPos + imageHeight - 24;
        int craftX = leftPos + imageWidth - 25 - 40;
        int backX = craftX - 4 - 15;
        int amountX = backX - 4 - 50;

        ButtonText buttonBack = new ButtonText(backX, y, 15, 20,
                Component.translatable("gui.integratedterminals.terminal_storage.step.back"),
                Component.literal("<"),
                (b) -> returnToCraftingOptionAmount(),
                true);
        buttonBack.setTooltip(Tooltip.create(Component.translatable("gui.integratedterminals.terminal_storage.step.back")));
        addRenderableWidget(buttonBack);

        // The label of the checkbox is left out if there is no room for it
        Component notify = Component.translatable("gui.integratedterminals.terminal_storage.step.craft.notify");
        int notifyX = Math.min(leftPos + 72, viewButtonsRight + 4);
        if (notifyX + 17 + 4 + font.width(notify) > amountX - 2) {
            notify = Component.empty();
        }
        addRenderableWidget(Checkbox.builder(notify, font)
                .pos(notifyX, topPos + imageHeight - 22)
                .selected(getMenu().isNotifyOnCompletion())
                .tooltip(Tooltip.create(Component.translatable("gui.integratedterminals.terminal_storage.step.craft.notify.info")))
                .onValueChange((widget, selected) -> getMenu().setNotifyOnCompletion(selected))
                .build());

        amountField = new WidgetNumberField(font, amountX, y + 3, 50, 14, true,
                Component.translatable("gui.integratedterminals.amount"), true);
        amountField.setPositiveOnly(true);
        amountField.setMaxLength(5);
        amountField.setMaxValue(10000);
        amountField.setMinValue(1);
        amountField.setVisible(true);
        amountField.setCanLoseFocus(true);
        if (this.amountText == null) {
            this.amountText = Integer.toString(amountField.validateNumber(getMenu().getCraftingOptionGuiData().getAmount()));
        }
        amountField.setValue(this.amountText);
        amountField.setTooltip(Tooltip.create(Component.translatable("gui.integratedterminals.amount")));
        addRenderableWidget(amountField);
        if (this.amountFocused) {
            amountField.setFocused(true);
            setFocused(amountField);
        }

        addRenderableWidget(buttonConfirm = new ButtonText(craftX, y, 40, 20,
                Component.translatable("gui.integratedterminals.terminal_storage.step.craft"),
                Component.translatable("gui.integratedterminals.terminal_storage.step.craft").withStyle(ChatFormatting.YELLOW),
                createServerPressable(ContainerTerminalStorageCraftingPlanBase.BUTTON_START, (b) -> {}),
                true));
        updateAmountState();
    }

    /**
     * @return The amount in the amount field, or -1 if it holds no number.
     */
    private int getFieldAmount() {
        try {
            return this.amountField == null ? -1 : this.amountField.getInt();
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * @return If the shown plan is not (yet) the plan for the amount in the amount field.
     */
    private boolean isAmountPending() {
        return this.amountChangedAt != 0
                || !getMenu().isAmountAnswered()
                || getFieldAmount() != getMenu().getCraftingOptionGuiData().getAmount();
    }

    private void updateAmountState() {
        boolean pending = isAmountPending();
        if (this.amountField != null) {
            this.amountField.setTextColor(pending ? 16777045 : 16777215);
        }
        if (this.buttonConfirm != null) {
            this.buttonConfirm.active = this.activeView != null && this.activeView.isValid() && !pending;
        }
    }

    /**
     * Request a plan for the amount in the amount field, if it differs from the amount of the current plan.
     */
    private void applyAmount() {
        this.amountChangedAt = 0;
        int amount = getFieldAmount();
        if (amount > 0 && amount != getMenu().getCraftingOptionGuiData().getAmount()) {
            // While an earlier request is unanswered, the shown plan is still the one to compare with
            if (getMenu().isAmountAnswered() || this.craftingPlanFlatPrevious == null) {
                this.craftingPlanFlatPrevious = this.craftingPlanFlat;
            }
            getMenu().requestAmount(amount);
        }
        updateAmountState();
    }

    private void changeAmount(int difference) {
        if (this.amountField != null) {
            int amount = getFieldAmount();
            if (amount < 0) {
                amount = getMenu().getCraftingOptionGuiData().getAmount();
            }
            this.amountField.setValue(Integer.toString(this.amountField.validateNumber(amount + difference)));
        }
    }

    private static int getAmountStep() {
        return hasControlDown() ? 100 : hasShiftDown() ? 10 : 1;
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.amountField != null) {
            this.amountFocused = this.amountField.isFocused();
            // When the field is left with something else than a valid amount in it, show what it stands for
            if (!this.amountFocused && this.amountChangedAt == 0) {
                int amount = getFieldAmount();
                String text = Integer.toString(amount > 0 ? amount : getMenu().getCraftingOptionGuiData().getAmount());
                if (!text.equals(this.amountField.getValue())) {
                    this.amountField.setValue(text);
                }
            }
            if (!this.amountField.getValue().equals(this.amountText)) {
                this.amountText = this.amountField.getValue();
                this.amountChangedAt = Util.getMillis();
            }
            if (this.amountChangedAt != 0 && Util.getMillis() - this.amountChangedAt >= AMOUNT_DELAY_MS) {
                applyAmount();
            }
            updateAmountState();
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.amountField != null && this.amountField.isFocused() && keyCode != GLFW.GLFW_KEY_ESCAPE) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                // Enter confirms the amount, not the plan that was made for another amount
                this.amountText = this.amountField.getValue();
                applyAmount();
                this.amountField.setFocused(false);
                setFocused(null);
            } else if (keyCode == GLFW.GLFW_KEY_UP) {
                changeAmount(getAmountStep());
            } else if (keyCode == GLFW.GLFW_KEY_DOWN) {
                changeAmount(-getAmountStep());
            } else {
                this.amountField.keyPressed(keyCode, scanCode, modifiers);
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char character, int modifiers) {
        if (this.amountField != null && this.amountField.isFocused()) {
            this.amountField.charTyped(character, modifiers);
            return true;
        }
        return super.charTyped(character, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int mouseButton) {
        if (this.amountField != null && this.amountField.isFocused() && !this.amountField.isMouseOver(mouseX, mouseY)) {
            this.amountField.setFocused(false);
            if (getFocused() == this.amountField) {
                setFocused(null);
            }
        }
        return super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double mouseZ, double delta) {
        if (this.amountField != null && delta != 0 && this.amountField.isMouseOver(mouseX, mouseY)) {
            changeAmount(delta > 0 ? getAmountStep() : -getAmountStep());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, mouseZ, delta);
    }

    @Override
    protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.buttonConfirm != null && this.buttonConfirm.active
                && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            buttonConfirm.onPress();
            return true;
        }
        return false;
    }

    /**
     * Go back to the gui in which the crafting amount can be set.
     * If no crafting option is known, the terminal itself is opened again.
     */
    private void returnToCraftingOptionAmount() {
        CraftingOptionGuiData data = getMenu().getCraftingOptionGuiData();
        if (data.getCraftingOption() == null) {
            returnToTerminalStorage();
        } else {
            IntegratedTerminals._instance.getPacketHandler().sendToServer(
                    new TerminalStorageIngredientOpenCraftingJobAmountGuiPacket(getMenu().getPlayerIInventory().player.registryAccess(), data));
        }
    }

    private void returnToTerminalStorage() {
        CraftingOptionGuiData data = getMenu().getCraftingOptionGuiData();
        data.getLocation().openContainerFromClient(data);
    }

    /**
     * Show a plan that just arrived.
     * Once the first plan has been shown, the view that is being looked at is kept if the new plan has that view.
     */
    private void onCraftingPlanChanged() {
        GuiCraftingPlanToggler.CraftingPlanDisplayMode mode = this.guiCraftingPlanToggler.getCraftingPlanDisplayMode();
        boolean keepView = this.planReceived && (mode == GuiCraftingPlanToggler.CraftingPlanDisplayMode.FLAT
                ? this.craftingPlanFlat != null
                : (mode == GuiCraftingPlanToggler.CraftingPlanDisplayMode.TREE || mode == GuiCraftingPlanToggler.CraftingPlanDisplayMode.GRAPH)
                        && this.craftingPlan != null);
        if (!keepView) {
            this.guiCraftingPlanToggler.setCraftingPlanDisplayMode(null);
        }
        this.init();
    }

    @Override
    public void onUpdate(int valueId, CompoundTag value) {
        super.onUpdate(valueId, value);
        if (getMenu().getCraftingPlanNotifierId() == valueId) {
            // The plan is empty if it is too large to be sent, in which case there is only a flat plan
            this.craftingPlan = value.isEmpty() ? null : getMenu().getCraftingOptionGuiData().getCraftingOption().getHandler().deserializeCraftingPlan(getMenu().getPlayerIInventory().player.registryAccess(), value);
            onCraftingPlanChanged();
        }
        if (getMenu().getCraftingPlanFlatNotifierId() == valueId) {
            this.craftingPlanFlat = getMenu().getCraftingOptionGuiData().getCraftingOption().getHandler().deserializeCraftingPlanFlat(getMenu().getPlayerIInventory().player.registryAccess(), value);
            onCraftingPlanChanged();
        }
        if (getMenu().getAmountAnsweredValueId() == valueId) {
            this.planReceived = true;
            updateAmountState();
        }
    }

}
