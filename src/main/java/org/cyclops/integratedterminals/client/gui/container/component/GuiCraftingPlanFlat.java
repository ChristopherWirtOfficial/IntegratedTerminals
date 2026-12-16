package org.cyclops.integratedterminals.client.gui.container.component;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.cyclops.commoncapabilities.api.ingredient.IPrototypedIngredient;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.commoncapabilities.api.ingredient.IngredientInstanceWrapper;
import org.cyclops.cyclopscore.client.gui.GuiGraphicsExtended;
import org.cyclops.cyclopscore.client.gui.component.WidgetScrollBar;
import org.cyclops.cyclopscore.helper.Helpers;
import org.cyclops.cyclopscore.helper.L10NHelpers;
import org.cyclops.cyclopscore.helper.RenderHelpers;
import org.cyclops.integratedterminals.Capabilities;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.ITerminalCraftingPlanFlat;
import org.cyclops.integratedterminals.client.gui.container.ContainerScreenTerminalStorage;
import org.cyclops.integratedterminals.core.client.gui.CraftingOptionGuiData;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;

/**
 * A gui component for visualizing {@link CraftingOptionGuiData} as a flat list.
 *
 * The using gui must call the following methods from its respective method:
 * * {@link #render(GuiGraphics, int, int, float)}
 * * {@link #drawGuiContainerBackgroundLayer(GuiGraphics, float, int, int)}
 * * {@link #drawGuiContainerForegroundLayer(GuiGraphics, int, int)}
 * * {@link #mouseScrolled(double, double, double, double)}}
 * * {@link #mouseDragged(double, double, int, double, double)}}
 *
 * @author rubensworks
 */
public class GuiCraftingPlanFlat extends AbstractWidget implements IGuiCraftingPlanView {

    private static final int COLUMNS = 2;
    private static final int COLUMN_PADDING = 2;
    private static final int ELEMENT_WIDTH = 110;
    private static final int ELEMENT_HEIGHT = 16;
    private static final int ELEMENT_HEIGHT_TOTAL = 18;

    protected static final int TICK_DELAY = 30;

    private final AbstractContainerScreen parentGui;
    private final int guiLeft;
    private final int guiTop;
    private final List<GuiCraftingPlanFlat.Element> elements;
    private final List<GuiCraftingPlanFlat.Element> visibleElements;
    private final boolean valid;
    private final WidgetScrollBar scrollBar;
    private final GuiCraftingPlanHeader header;

    private int firstRow;

    public GuiCraftingPlanFlat(AbstractContainerScreen parentGui, ITerminalCraftingPlanFlat<?> craftingPlan, int guiLeft, int guiTop, int x, int y, int visibleRows) {
        this(parentGui, craftingPlan, null, guiLeft, guiTop, x, y, visibleRows);
    }

    /**
     * @param parentGui The gui that the plan is drawn in.
     * @param craftingPlan The plan to show.
     * @param previousCraftingPlan The plan that was shown before, to mark what changed. Null to mark nothing.
     * @param guiLeft The left position of the gui.
     * @param guiTop The top position of the gui.
     * @param x The X position within the gui.
     * @param y The Y position within the gui.
     * @param visibleRows The number of rows that are visible at once.
     */
    public GuiCraftingPlanFlat(AbstractContainerScreen parentGui, ITerminalCraftingPlanFlat<?> craftingPlan,
                               @Nullable ITerminalCraftingPlanFlat<?> previousCraftingPlan,
                               int guiLeft, int guiTop, int x, int y, int visibleRows) {
        super(x, y, 0, 0, Component.literal(""));
        this.parentGui = parentGui;
        this.guiLeft = guiLeft;
        this.guiTop = guiTop;
        this.elements = getElements(craftingPlan, previousCraftingPlan);
        this.visibleElements = Lists.newArrayList(this.elements);
        this.valid = craftingPlan.getStatus().isValid();
        this.scrollBar = new WidgetScrollBar(guiLeft + x + 227, guiTop + y + 0, 178, Component.translatable("gui.cyclopscore.scrollbar"), this::setFirstRow, visibleRows);
        refreshList();
        this.header = GuiCraftingPlanHeader.forPlan(craftingPlan);
    }

    public void inheritVisualizationState(GuiCraftingPlanFlat guiCraftingPlan) {
        // Inherit scroll state
        float lastScroll = guiCraftingPlan.scrollBar.getCurrentScroll();
        this.scrollBar.scrollTo(lastScroll);

        // Recalculate visible items
        refreshList();
    }

    protected void refreshList() {
        this.scrollBar.setTotalRows((int) Math.ceil(visibleElements.size() / COLUMNS));
    }

    public void setFirstRow(int firstRow) {
        this.firstRow = Math.max(0, firstRow);
    }

    protected int getTick() {
        return (int) Minecraft.getInstance().level.getGameTime() / TICK_DELAY;
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int p_268034_, int p_268009_, float p_268085_) {

    }

    protected List<Element> getVisibleElements() {
        return this.visibleElements.subList(firstRow, Math.min(this.visibleElements.size(), firstRow + scrollBar.getVisibleRows()));
    }

    public void drawGuiContainerLayer(GuiGraphics guiGraphics, int guiLeft, int guiTop, ContainerScreenTerminalStorage.DrawLayer layer, float partialTick, int mouseX, int mouseY) {
        int offsetY = 0;
        int column = 0;
        for (GuiCraftingPlanFlat.Element element : getVisibleElements()) {
            drawElement(guiGraphics, element, guiLeft + getX() + (column * (ELEMENT_WIDTH + COLUMN_PADDING)), guiTop + getY() + offsetY, ELEMENT_WIDTH + (column == 0 ? 1 : 0), ELEMENT_HEIGHT, layer, partialTick, mouseX, mouseY);

            column++;
            if (column >= COLUMNS) {
                column = 0;
                offsetY += ELEMENT_HEIGHT_TOTAL;
            }
        }
    }

    private void drawElement(GuiGraphics guiGraphics, Element element, int x, int y, int width, int height, ContainerScreenTerminalStorage.DrawLayer layer, float partialTick, int mouseX, int mouseY) {
        if (layer == ContainerScreenTerminalStorage.DrawLayer.BACKGROUND) {
            // Draw background
            guiGraphics.fill(x, y, x + width, y + height + 1, element.getColor());
            drawElementChanges(guiGraphics, element, x, y, width, height);
        }

        int xOriginal = x;

        // Draw instance (rotate over alternatives if present)
        List<IPrototypedIngredient<?, ?>> instances = element.getInstances();
        if (!instances.isEmpty()) {
            int tick = getTick();
            IPrototypedIngredient<?, ?> output = instances.get(tick % instances.size());
            IngredientComponent<?, ?> ingredientComponent = output.getComponent();
            long quantity = ((IngredientComponent) ingredientComponent).getMatcher().getQuantity(output.getPrototype());
            int finalX = x;
            int finalY = y;
            ingredientComponent.getCapability(Capabilities.IngredientComponentTerminalStorageHandler.INGREDIENT)
                    .ifPresent(h -> h.drawInstance(guiGraphics, output.getPrototype(), quantity,
                            "", this.parentGui, layer, partialTick, finalX, finalY, mouseX, mouseY, null));
        }

        x = xOriginal + width - 50;
        if (layer == ContainerScreenTerminalStorage.DrawLayer.BACKGROUND) {
            // Draw counters
            int moved = 0;
            if (element.getStorageQuantity() > 0) {
                renderItem(guiGraphics, new ItemStack(Blocks.CHEST), x, y, 0.45F);
                RenderHelpers.drawScaledString(guiGraphics.pose(), guiGraphics.bufferSource(), Minecraft.getInstance().font, L10NHelpers.localize("gui.integratedterminals.terminal_storage.stored", element.getStorageQuantity()), x + 9, y + 1, 0.5F, 16777215, true, Font.DisplayMode.NORMAL);
                y += 8;
                moved++;
            }
            if (element.getToCraftQuantity() > 0) {
                renderItem(guiGraphics, new ItemStack(Items.PAINTING), x, y, 0.45F);
                RenderHelpers.drawScaledString(guiGraphics.pose(), guiGraphics.bufferSource(), Minecraft.getInstance().font, L10NHelpers.localize("gui.integratedterminals.terminal_storage.to_craft", element.getToCraftQuantity()), x + 9, y + 1, 0.5F, 16777215, true, Font.DisplayMode.NORMAL);
                y += 8;
                moved++;
            }
            if (element.getCraftingQuantity() > 0) {
                if (moved == 2) {
                    y -= 16;
                    x -= 44;
                }
                renderItem(guiGraphics, new ItemStack(Blocks.CRAFTING_TABLE), x, y, 0.45F);
                RenderHelpers.drawScaledString(guiGraphics.pose(), guiGraphics.bufferSource(), Minecraft.getInstance().font, L10NHelpers.localize("gui.integratedterminals.terminal_storage.crafting", element.getCraftingQuantity()), x + 9, y + 1, 0.5F, 16777215, true, Font.DisplayMode.NORMAL);
                y += 8;
                moved++;
            }
            if (element.getMissingQuantity() > 0) {
                if (moved == 2) {
                    y -= 16;
                    x -= 44;
                }
                renderItem(guiGraphics, new ItemStack(Blocks.BARRIER), x, y, 0.45F);
                RenderHelpers.drawScaledString(guiGraphics.pose(), guiGraphics.bufferSource(), Minecraft.getInstance().font, L10NHelpers.localize("gui.integratedterminals.terminal_storage.missing", element.getMissingQuantity()), x + 9, y + 1, 0.5F, 16777215, true, Font.DisplayMode.NORMAL);
            }
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    /**
     * Mark what changed in the given element compared to the previously shown plan,
     * in the space between the instance and the counters.
     */
    private void drawElementChanges(GuiGraphics guiGraphics, Element element, int x, int y, int width, int height) {
        if (element.isNewlyMissing()) {
            guiGraphics.renderOutline(x, y, width, height + 1, Helpers.RGBAToInt(255, 40, 40, 255));
        }
        // With three or more counters, the counters take up (part of) this space as well
        int line = Math.max(0, element.getCounters() - 2);
        if (element.getQuantityChange() != 0 && line < 2) {
            String change = (element.getQuantityChange() > 0 ? "\u25B2 +" : "\u25BC ") + element.getQuantityChange();
            RenderHelpers.drawScaledString(guiGraphics.pose(), guiGraphics.bufferSource(), Minecraft.getInstance().font,
                    change, x + 18, y + 1 + line * 8, 0.5F, 16777215, true, Font.DisplayMode.NORMAL);
            line++;
        }
        if (element.getMissingQuantityChange() != 0 && line < 2) {
            String change = (element.getMissingQuantityChange() > 0 ? "+" : "") + element.getMissingQuantityChange();
            RenderHelpers.drawScaledString(guiGraphics.pose(), guiGraphics.bufferSource(), Minecraft.getInstance().font,
                    L10NHelpers.localize("gui.integratedterminals.terminal_storage.missing", change),
                    x + 18, y + 1 + line * 8, 0.5F, 16777215, true, Font.DisplayMode.NORMAL);
        }
    }

    protected static void renderItem(GuiGraphics guiGraphics, ItemStack itemStack, int x, int y, float scale) {
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(x, y, 0);
        guiGraphics.pose().scale(scale, scale, scale);
        RenderSystem.applyModelViewMatrix();

        GuiGraphicsExtended renderItem = new GuiGraphicsExtended(guiGraphics);
        GlStateManager._enableBlend();
        GlStateManager._blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        Lighting.setupFor3DItems();
        GlStateManager._enableDepthTest();
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        guiGraphics.renderItem(itemStack, 0, 0);
        renderItem.renderItemDecorations(Minecraft.getInstance().font, itemStack, 0, 0, "");
        Lighting.setupForFlatItems();

        guiGraphics.pose().popPose();
        RenderSystem.applyModelViewMatrix();
    }

    public static String getDurationString(long tickDuration) {
        return GuiCraftingPlan.getDurationString(tickDuration);
    }

    public void drawGuiContainerBackgroundLayer(GuiGraphics guiGraphics, float partialTicks, int mouseX, int mouseY) {
        header.drawBackground(guiGraphics, guiLeft + getX(), guiTop + getY(), GuiCraftingPlan.VIEW_WIDTH);

        drawGuiContainerLayer(guiGraphics, guiLeft, guiTop, ContainerScreenTerminalStorage.DrawLayer.BACKGROUND, partialTicks, mouseX, mouseY);
        scrollBar.render(guiGraphics, mouseX, mouseY, partialTicks);
    }

    public void drawGuiContainerForegroundLayer(GuiGraphics guiGraphics, int mouseX, int mouseY) {
        drawGuiContainerLayer(guiGraphics, 0, 0, ContainerScreenTerminalStorage.DrawLayer.FOREGROUND, 0, mouseX, mouseY);
        header.drawForeground(this.parentGui, guiGraphics, getX(), getY(), mouseX, mouseY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double mouseZ, double scroll) {
        return scrollBar.mouseScrolled(mouseX, mouseY, mouseZ, scroll);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int mouseButton, double offsetX, double offsetY) {
        return scrollBar.mouseDragged(mouseX, mouseY, mouseButton, offsetX, offsetY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int mouseButton) {
        return false;
    }

    public static List<GuiCraftingPlanFlat.Element> getElements(ITerminalCraftingPlanFlat<?> craftingPlan) {
        return getElements(craftingPlan, null);
    }

    /**
     * @param craftingPlan A plan.
     * @param previousCraftingPlan The plan that was shown before, or null.
     * @return The elements of the plan, which know how they differ from the same ingredient in the previous plan.
     */
    public static List<GuiCraftingPlanFlat.Element> getElements(ITerminalCraftingPlanFlat<?> craftingPlan,
                                                                @Nullable ITerminalCraftingPlanFlat<?> previousCraftingPlan) {
        List<GuiCraftingPlanFlat.Element> elements = Lists.newArrayList();
        for (ITerminalCraftingPlanFlat.IEntry entry : craftingPlan.getEntries()) {
            addElements(entry, elements);
        }
        if (previousCraftingPlan != null) {
            Map<Object, GuiCraftingPlanFlat.Element> previousElements = Maps.newHashMap();
            for (GuiCraftingPlanFlat.Element element : getElements(previousCraftingPlan, null)) {
                Object key = element.getKey();
                if (key != null) {
                    previousElements.put(key, element);
                }
            }
            elements.replaceAll(element -> {
                Object key = element.getKey();
                return key == null ? element : element.comparedTo(previousElements.get(key));
            });
        }
        return elements;
    }

    protected static void addElements(ITerminalCraftingPlanFlat.IEntry craftingPlan, List<GuiCraftingPlanFlat.Element> elements) {
        elements.add(new Element(
                craftingPlan.getInstances(),
                craftingPlan.getQuantityInStorage(),
                craftingPlan.getQuantityToCraft(),
                craftingPlan.getQuantityCrafting(),
                craftingPlan.getQuantityMissing()
        ));
    }

    public boolean isValid() {
        return valid;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput p_259858_) {

    }

    public static class Element {

        private final List<IPrototypedIngredient<?, ?>> instances;
        private final long storageQuantity;
        private final long toCraftQuantity;
        private final long craftingQuantity;
        private final long missingQuantity;
        private final long quantityChange;
        private final long missingQuantityChange;
        private final boolean newlyMissing;

        public Element(List<IPrototypedIngredient<?, ?>> instances,
                       long storageQuantity, long toCraftQuantity, long craftingQuantity, long missingQuantity) {
            this(instances, storageQuantity, toCraftQuantity, craftingQuantity, missingQuantity, 0, 0, false);
        }

        public Element(List<IPrototypedIngredient<?, ?>> instances,
                       long storageQuantity, long toCraftQuantity, long craftingQuantity, long missingQuantity,
                       long quantityChange, long missingQuantityChange, boolean newlyMissing) {
            this.instances = instances;
            this.storageQuantity = storageQuantity;
            this.toCraftQuantity = toCraftQuantity;
            this.craftingQuantity = craftingQuantity;
            this.missingQuantity = missingQuantity;
            this.quantityChange = quantityChange;
            this.missingQuantityChange = missingQuantityChange;
            this.newlyMissing = newlyMissing;
        }

        /**
         * @param previous The element for the same ingredient in the plan that was shown before,
         *                 or null if that plan did not need this ingredient.
         * @return This element, knowing how it differs from the given one.
         */
        public Element comparedTo(@Nullable Element previous) {
            long previousQuantity = previous == null ? 0 : previous.getQuantity();
            long previousMissingQuantity = previous == null ? 0 : previous.getMissingQuantity();
            return new Element(instances, storageQuantity, toCraftQuantity, craftingQuantity, missingQuantity,
                    getQuantity() - previousQuantity, missingQuantity - previousMissingQuantity,
                    missingQuantity > 0 && previousMissingQuantity == 0);
        }

        /**
         * @return Something that is equal for elements of the same ingredient, whatever their quantities.
         *         Null if this element has no ingredient.
         */
        @Nullable
        @SuppressWarnings({"rawtypes", "unchecked"})
        public Object getKey() {
            if (instances.isEmpty()) {
                return null;
            }
            IPrototypedIngredient<?, ?> instance = instances.get(0);
            IngredientComponent component = instance.getComponent();
            return new IngredientInstanceWrapper(component, component.getMatcher().withQuantity(instance.getPrototype(), 1));
        }

        /**
         * @return How much of this ingredient the plan needs in total, wherever it comes from.
         */
        public long getQuantity() {
            return storageQuantity + toCraftQuantity + craftingQuantity + missingQuantity;
        }

        /**
         * @return The number of counters that are shown for this element.
         */
        public int getCounters() {
            return (storageQuantity > 0 ? 1 : 0) + (toCraftQuantity > 0 ? 1 : 0)
                    + (craftingQuantity > 0 ? 1 : 0) + (missingQuantity > 0 ? 1 : 0);
        }

        /**
         * @return The difference in {@link #getQuantity()} with the plan that was shown before.
         */
        public long getQuantityChange() {
            return quantityChange;
        }

        /**
         * @return The difference in {@link #getMissingQuantity()} with the plan that was shown before.
         */
        public long getMissingQuantityChange() {
            return missingQuantityChange;
        }

        /**
         * @return If something of this ingredient is missing, while nothing of it was in the plan that was shown before.
         */
        public boolean isNewlyMissing() {
            return newlyMissing;
        }

        public List<IPrototypedIngredient<?, ?>> getInstances() {
            return instances;
        }

        public long getStorageQuantity() {
            return storageQuantity;
        }

        public long getToCraftQuantity() {
            return toCraftQuantity;
        }

        public long getCraftingQuantity() {
            return craftingQuantity;
        }

        public long getMissingQuantity() {
            return missingQuantity;
        }

        public int getColor() {
            if (getMissingQuantity() > 0) {
                return Helpers.RGBAToInt(250, 10, 13, 150);
            }
            if (getCraftingQuantity() > 0) {
                return Helpers.RGBAToInt(43, 174, 231, 150);
            }
            if (getToCraftQuantity() > 0) {
                return Helpers.RGBAToInt(243, 245, 150, 150);
            }
            return Helpers.RGBAToInt(43, 231, 47, 150);
        }
    }

}
