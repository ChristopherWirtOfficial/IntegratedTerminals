package org.cyclops.integratedterminals.core.terminalstorage;

import com.google.common.base.Predicates;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.apache.logging.log4j.Level;
import org.cyclops.commoncapabilities.api.ingredient.IIngredientMatcher;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.cyclopscore.client.gui.image.Images;
import org.cyclops.cyclopscore.helper.GuiHelpers;
import org.cyclops.cyclopscore.helper.Helpers;
import org.cyclops.cyclopscore.helper.L10NHelpers;
import org.cyclops.cyclopscore.helper.MinecraftHelpers;
import org.cyclops.cyclopscore.helper.RenderHelpers;
import org.cyclops.cyclopscore.helper.StringHelpers;
import org.cyclops.cyclopscore.ingredient.collection.IIngredientCollapsedCollectionMutable;
import org.cyclops.cyclopscore.ingredient.collection.IngredientArrayList;
import org.cyclops.cyclopscore.ingredient.collection.IngredientCollectionHelpers;
import org.cyclops.cyclopscore.ingredient.collection.diff.IngredientCollectionDiff;
import org.cyclops.cyclopscore.ingredient.collection.diff.IngredientCollectionDiffHelpers;
import org.cyclops.integrateddynamics.api.ingredient.IIngredientComponentStorageObservable;
import org.cyclops.integrateddynamics.api.network.IPositionedAddonsNetwork;
import org.cyclops.integratedterminals.Capabilities;
import org.cyclops.integratedterminals.GeneralConfig;
import org.cyclops.integratedterminals.IntegratedTerminals;
import org.cyclops.integratedterminals.api.ingredient.IIngredientComponentTerminalStorageHandler;
import org.cyclops.integratedterminals.api.ingredient.IIngredientInstanceSorter;
import org.cyclops.integratedterminals.api.terminalstorage.ITerminalButton;
import org.cyclops.integratedterminals.api.terminalstorage.ITerminalRowColumnProvider;
import org.cyclops.integratedterminals.api.terminalstorage.ITerminalStorageTabClient;
import org.cyclops.integratedterminals.api.terminalstorage.ITerminalStorageTabCommon;
import org.cyclops.integratedterminals.api.terminalstorage.TerminalClickType;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.ITerminalCraftingOption;
import org.cyclops.integratedterminals.api.terminalstorage.event.TerminalStorageTabClientLoadButtonsEvent;
import org.cyclops.integratedterminals.api.terminalstorage.event.TerminalStorageTabClientSearchFieldUpdateEvent;
import org.cyclops.integratedterminals.client.gui.container.ContainerScreenTerminalStorage;
import org.cyclops.integratedterminals.core.client.gui.CraftingOptionGuiData;
import org.cyclops.integratedterminals.core.terminalstorage.button.TerminalButtonFilterCrafting;
import org.cyclops.integratedterminals.core.terminalstorage.button.TerminalButtonScaleGui;
import org.cyclops.integratedterminals.core.terminalstorage.button.TerminalButtonSort;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.HandlerWrappedTerminalCraftingOption;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.PendingCraftingJobOutput;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.PendingCraftingJobOutputEntry;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.PendingCraftingJobOutputs;
import org.cyclops.integratedterminals.core.terminalstorage.crafting.TerminalStorageTabIngredientCraftingHandlers;
import org.cyclops.integratedterminals.core.terminalstorage.query.IIngredientQuery;
import org.cyclops.integratedterminals.core.terminalstorage.slot.TerminalStorageSlotIngredient;
import org.cyclops.integratedterminals.core.terminalstorage.slot.TerminalStorageSlotIngredientCraftingOption;
import org.cyclops.integratedterminals.inventory.container.ContainerTerminalStorageBase;
import org.cyclops.integratedterminals.network.packet.TerminalStorageIngredientSlotClickPacket;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A client-side storage terminal ingredient tab.
 * @param <T> The instance type.
 * @param <M> The matching condition parameter.
 * @author rubensworks
 */
public class TerminalStorageTabIngredientComponentClient<T, M>
        implements ITerminalStorageTabClient<TerminalStorageSlotIngredient<T, M>> {

    static {
        NeoForge.EVENT_BUS.register(TerminalStorageTabIngredientComponentClient.class);
    }

    private final ResourceLocation name;
    protected final IngredientComponent<T, M> ingredientComponent;
    private final IIngredientComponentTerminalStorageHandler<T, M> ingredientComponentViewHandler;
    private final ItemStack icon;
    protected final ContainerTerminalStorageBase container;
    private final List<ITerminalButton<?, ?, ?>> buttons;

    private final Int2ObjectMap<IIngredientCollapsedCollectionMutable<T, M>> ingredientsUnsortedViews;
    private final TerminalStorageIngredientPredictions<T, M> predictions;
    private final Int2ObjectMap<List<InstanceWithMetadata<T>>> filteredIngredientsViews;
    private final Int2ObjectMap<List<InstanceWithMetadata<T>>> lastFilteredIngredientsViews;
    private final Int2ObjectMap<Collection<HandlerWrappedTerminalCraftingOption<T>>> craftingOptions;
    /**
     * The outputs of all crafting options per channel, as they are shown in the ingredients views.
     * These only change together with {@link #craftingOptions}, so they are kept across storage changes.
     */
    private final Int2ObjectMap<List<InstanceWithMetadata<T>>> craftingOptionIngredients;
    /**
     * The filtered and sorted crafting option outputs per channel.
     * These do not depend on the stored ingredients, so they are kept across storage changes as well.
     */
    private final Int2ObjectMap<FilteredCraftingOptionIngredients<T>> filteredCraftingOptionIngredients;
    private PendingCraftingJobOutputs<T, M> pendingCraftingJobOutputs;

    private final Int2LongMap maxQuantities;
    private final Int2LongMap totalQuantities;
    private final IntSet channels;
    /**
     * If the wildcard ingredients view is the very same collection as the view of the single
     * channel this tab knows about. Only {@link #updateWildcardViewAlias()} changes this.
     */
    private boolean wildcardViewAliased;
    private boolean enabled;
    private int activeSlotId;
    private int activeSlotQuantity;
    private int activeChannel;
    /**
     * If the selected instance still has to be looked up again in the ingredients view of the active channel,
     * because a change that the user did not cause has invalidated the view it was selected in.
     * As long as this is true, {@link #activeSlotId} is a position in that previous view.
     * Only {@link #rememberActiveInstance(int)}, {@link #restoreActiveInstance(List)}
     * and {@link #resetActiveSlot()} change this.
     */
    private boolean activeSlotOutdated;
    /**
     * The selected instance that has to be looked up again if {@link #activeSlotOutdated} is true.
     */
    @Nullable
    private T rememberedActiveInstance;
    private int lastChangeId;
    private int lastClickId;
    private boolean sortingPaused;

    @SubscribeEvent
    public static void onToolTip(ItemTooltipEvent event) {
        // If this tab is active, render the quantity in all player inventory item tooltips.
        if (event.getEntity() != null && event.getEntity().containerMenu instanceof ContainerTerminalStorageBase) {
            ContainerTerminalStorageBase<?> container = (ContainerTerminalStorageBase<?>) event.getEntity().containerMenu;
            ITerminalStorageTabClient<?> tab = container.getTabsClient().get(container.getSelectedTab());
            if (tab instanceof TerminalStorageTabIngredientComponentClient) {
                IIngredientComponentTerminalStorageHandler handler = ((TerminalStorageTabIngredientComponentClient) tab).ingredientComponentViewHandler;
                Object instance = handler.getInstance(event.getItemStack());
                if (!(instance instanceof ItemStack)) {
                    handler.addQuantityTooltip(event.getToolTip(), instance);
                }
            }
        }
    }

    public TerminalStorageTabIngredientComponentClient(ContainerTerminalStorageBase container, ResourceLocation name,
                                                       IngredientComponent<?, ?> ingredientComponent) {
        this.name = name;
        this.ingredientComponent = (IngredientComponent<T, M>) ingredientComponent;
        this.ingredientComponentViewHandler = this.ingredientComponent.getCapability(Capabilities.IngredientComponentTerminalStorageHandler.INGREDIENT)
        .orElseThrow(() -> new IllegalStateException("Could not find an ingredient terminal storage handler"));
        this.icon = ingredientComponentViewHandler.getIcon();
        this.container = container;

        List<ITerminalButton<?, ?, ?>> buttons = Lists.newArrayList();
        loadButtons(buttons);
        TerminalStorageTabClientLoadButtonsEvent event = new TerminalStorageTabClientLoadButtonsEvent(container, this, buttons);
        NeoForge.EVENT_BUS.post(event);
        this.buttons = event.getButtons();

        this.ingredientsUnsortedViews = new Int2ObjectOpenHashMap<>();
        this.predictions = new TerminalStorageIngredientPredictions<>(this.ingredientComponent);
        this.filteredIngredientsViews = new Int2ObjectOpenHashMap<>();
        this.lastFilteredIngredientsViews = new Int2ObjectOpenHashMap<>();
        this.craftingOptions = new Int2ObjectOpenHashMap<>();
        this.craftingOptionIngredients = new Int2ObjectOpenHashMap<>();
        this.filteredCraftingOptionIngredients = new Int2ObjectOpenHashMap<>();
        this.pendingCraftingJobOutputs = new PendingCraftingJobOutputs<>(this.ingredientComponent,
                IPositionedAddonsNetwork.WILDCARD_CHANNEL);

        this.maxQuantities = new Int2LongOpenHashMap();
        this.totalQuantities = new Int2LongOpenHashMap();
        this.enabled = false;
        this.channels = new IntOpenHashSet();
        this.wildcardViewAliased = false;
        resetActiveSlot();

        this.lastChangeId = 0;
        this.lastClickId = 0;
        this.sortingPaused = false;

    }

    protected void loadButtons(List<ITerminalButton<?, ?, ?>> buttons) {
        // Add all sorting buttons
        for (IIngredientInstanceSorter<T> instanceSorter : ingredientComponentViewHandler.getInstanceSorters()) {
            buttons.add(new TerminalButtonSort<>(instanceSorter, container.getGuiState(), this));
        }

        // Add all crafting-related buttons
        if (!TerminalStorageTabIngredientCraftingHandlers.REGISTRY.getHandlers().isEmpty()) {
            buttons.add(new TerminalButtonFilterCrafting<>(container.getGuiState(), this));
        }

        // Add other buttons
        buttons.add(new TerminalButtonScaleGui<>(container.getGuiState(), this));
    }

    public IngredientComponent<T, M> getIngredientComponent() {
        return ingredientComponent;
    }

    @Override
    public void onSelect(int channel) {
        // Reload search box
        setInstanceFilter(channel, container.getGuiState().getSearch(getTabSettingsName().toString(), channel));

        // Reload button states
        for (ITerminalButton<?, ?, ?> button : getButtons()) {
            button.reloadFromState();
        }
    }

    @Override
    public void onDeselect(int channel) {

    }

    @Override
    public ResourceLocation getName() {
        return this.name;
    }

    @Override
    public ItemStack getIcon() {
        return this.icon;
    }

    @Override
    public List<Component> getTooltip() {
        return Lists.newArrayList(Component.translatable("gui.integratedterminals.terminal_storage.storage_name",
                Component.translatable(this.ingredientComponent.getTranslationKey())));
    }

    @Override
    public String getInstanceFilter(int channel) {
        if (container.getGuiState().hasSearch(getTabSettingsName().toString(), channel)) {
            return container.getGuiState().getSearch(getTabSettingsName().toString(), channel);
        }
        return "";
    }

    public Predicate<InstanceWithMetadata<T>> getInstanceFilterMetadata() {
        for (ITerminalButton<?, ?, ?> button : this.buttons) {
            if (button instanceof TerminalButtonFilterCrafting) {
                return ((TerminalButtonFilterCrafting) button).getEffectiveFilter();
            }
        }

        return Predicates.alwaysTrue();
    }

    /**
     * @return The comparator for grouping stored and craftable ingredients,
     *         or null if they should not be grouped.
     */
    @Nullable
    public Comparator<InstanceWithMetadata<T>> getCraftingOrder() {
        for (ITerminalButton<?, ?, ?> button : this.buttons) {
            if (button instanceof TerminalButtonFilterCrafting) {
                return ((TerminalButtonFilterCrafting<T>) button).getEffectiveOrder();
            }
        }

        return null;
    }

    public void resetFilteredIngredientsViews(int channel) {
        resetFilteredIngredientsViews(channel, true);
    }

    /**
     * Reset the filtered ingredients views of the given channel.
     * @param channel A channel id.
     * @param resetPausedSortingOrder If the ingredient order that is used to keep ingredient positions stable
     *                                while sorting is paused should be forgotten as well.
     *                                This should only be false for changes that are not caused by the user,
     *                                as user-triggered changes should always be applied immediately.
     */
    public void resetFilteredIngredientsViews(int channel, boolean resetPausedSortingOrder) {
        filteredIngredientsViews.remove(channel);
        if (resetPausedSortingOrder) {
            lastFilteredIngredientsViews.remove(channel);
            // The user can have changed how ingredients are filtered and sorted
            filteredCraftingOptionIngredients.remove(channel);
        }
    }

    /**
     * @return If the automatic re-sorting of ingredients is currently paused.
     */
    public boolean isSortingPaused() {
        return GeneralConfig.guiStoragePauseSortingWhileShifting && MinecraftHelpers.isShifted();
    }

    /**
     * Check if sorting has been paused or resumed since the last call,
     * and re-sort all ingredient views when sorting has been resumed.
     * @param channel A channel id.
     */
    protected void updateSortingPausedState(int channel) {
        boolean sortingPaused = isSortingPaused();
        if (this.sortingPaused != sortingPaused) {
            // Update the field before doing anything else, so that re-entrant calls become no-ops.
            this.sortingPaused = sortingPaused;
            if (!sortingPaused) {
                // Remember the selected instance, as re-sorting might change its position.
                rememberActiveInstance(channel);

                // Enforce a re-sorting of all views
                this.filteredIngredientsViews.clear();
                this.lastFilteredIngredientsViews.clear();
            }
        }
    }

    @Override
    public void setInstanceFilter(int channel, String filter) {
        TerminalStorageTabClientSearchFieldUpdateEvent event = new TerminalStorageTabClientSearchFieldUpdateEvent(this, filter);
        NeoForge.EVENT_BUS.post(event);
        filter = event.getSearchString();
        resetFilteredIngredientsViews(channel);
        container.getGuiState().setSearch(getTabSettingsName().toString(), channel, filter.toLowerCase(Locale.ENGLISH));
    }

    /**
     * If the wildcard ingredients view is the very same collection as the view of the single
     * channel this tab knows about.
     *
     * This only reports the current state. {@link #updateWildcardViewAlias()} establishes and
     * breaks the alias.
     *
     * @return If the wildcard view is aliased.
     */
    protected boolean isWildcardViewAliased() {
        return this.wildcardViewAliased;
    }

    /**
     * Establish or break the aliasing of the wildcard ingredients view, after the set of known
     * channels has changed.
     *
     * The wildcard view holds the sum over all channels, so with one channel it is an exact copy of
     * that channel's view. Letting the two share one collection means the ingredients are stored
     * and updated once instead of twice, which is the bulk of the client-side cost of opening a
     * terminal on a single-channel network.
     *
     * This is the only place that changes {@link #wildcardViewAliased} or the wildcard entry of
     * {@link #ingredientsUnsortedViews}, so callers can read either without side effects.
     */
    protected void updateWildcardViewAlias() {
        if (this.wildcardViewAliased) {
            if (this.channels.size() > 1) {
                // A second channel appeared, so the wildcard view has to become independent again.
                IIngredientCollapsedCollectionMutable<T, M> independent = IngredientCollectionHelpers
                        .createCollapsedCollection(getIngredientComponent());
                for (T instance : getRawUnfilteredIngredientsView(IPositionedAddonsNetwork.WILDCARD_CHANNEL)) {
                    independent.add(instance);
                }
                this.ingredientsUnsortedViews.put(IPositionedAddonsNetwork.WILDCARD_CHANNEL, independent);
                this.wildcardViewAliased = false;
            }
        } else if (this.channels.size() == 1
                && !this.ingredientsUnsortedViews.containsKey(IPositionedAddonsNetwork.WILDCARD_CHANNEL)) {
            // One channel, and the wildcard view holds nothing yet, so the two can share a collection.
            this.ingredientsUnsortedViews.put(IPositionedAddonsNetwork.WILDCARD_CHANNEL,
                    getRawUnfilteredIngredientsView(this.channels.iterator().nextInt()));
            this.wildcardViewAliased = true;
        }
    }

    public IIngredientCollapsedCollectionMutable<T, M> getRawUnfilteredIngredientsView(int channel) {
        IIngredientCollapsedCollectionMutable<T, M> ingredientsView = ingredientsUnsortedViews.get(channel);
        if (ingredientsView == null) {
            ingredientsView = IngredientCollectionHelpers.createCollapsedCollection(getIngredientComponent());
            ingredientsUnsortedViews.put(channel, ingredientsView);
        }
        return ingredientsView;
    }

    @Nullable
    public Collection<HandlerWrappedTerminalCraftingOption<T>> getCraftingOptions(int channel) {
        return craftingOptions.get(channel);
    }

    /**
     * Determine in which channels the given instance is stored, and in which quantity.
     * @param instance An instance, its quantity is ignored.
     * @return The stored quantity per channel, in ascending channel order.
     */
    public Int2LongMap getInstanceQuantitiesPerChannel(T instance) {
        return TerminalStorageChannels.getInstanceQuantitiesPerChannel(this.ingredientComponent, getChannels(),
                this::getRawUnfilteredIngredientsView, instance);
    }

    /**
     * Determine the channel that the given crafting option is available in.
     * @param craftingOption A crafting option.
     * @return A channel id, or empty if the crafting option is not available in any channel.
     */
    public OptionalInt getCraftingOptionChannel(HandlerWrappedTerminalCraftingOption<T> craftingOption) {
        for (int channel : getChannels()) {
            Collection<HandlerWrappedTerminalCraftingOption<T>> channeledCraftingOptions = getCraftingOptions(channel);
            if (channeledCraftingOptions != null
                    && channeledCraftingOptions.stream().anyMatch(option -> option == craftingOption)) {
                return OptionalInt.of(channel);
            }
        }
        return OptionalInt.empty();
    }

    /**
     * Called by the server when the outputs that running crafting jobs are still expected to produce have changed.
     * @param channel The channel the outputs were collected for.
     * @param entries All pending crafting job outputs of all ingredient components.
     */
    public synchronized void setPendingCraftingJobOutputs(int channel, List<PendingCraftingJobOutputEntry> entries) {
        PendingCraftingJobOutputs<T, M> pendingCraftingJobOutputs = new PendingCraftingJobOutputs<>(this.ingredientComponent, channel);
        for (PendingCraftingJobOutputEntry entry : entries) {
            if (entry.ingredient().getComponent() == this.ingredientComponent) {
                pendingCraftingJobOutputs.add((T) entry.ingredient().getPrototype(), entry.status());
            }
        }
        this.pendingCraftingJobOutputs = pendingCraftingJobOutputs;
    }

    /**
     * Get the quantity and status of the running crafting jobs that will produce the given instance.
     * @param channel A channel id.
     * @param instance An instance.
     * @return The pending crafting job output, or null if the given instance is not being crafted.
     */
    @Nullable
    public PendingCraftingJobOutput<T> getPendingCraftingJobOutput(int channel, T instance) {
        // The outputs are collected for the channel that is shown in the terminal,
        // so they don't apply anymore right after the shown channel has changed.
        return this.pendingCraftingJobOutputs.getChannel() == channel
                ? this.pendingCraftingJobOutputs.get(instance) : null;
    }

    /**
     * Check if the given instance is currently shown as a stored ingredient in the given channel.
     *
     * An instance can be shown twice: once as a stored ingredient, and once for each crafting option producing it.
     * This allows crafting option slots to defer to the stored ingredient slot for things
     * that apply to the instance as a whole, such as the indication of running crafting jobs.
     *
     * @param channel A channel id.
     * @param instance An instance.
     * @return If a stored ingredient slot is shown for the given instance.
     */
    public boolean isShownAsStoredInstance(int channel, T instance) {
        IIngredientMatcher<T, M> matcher = this.ingredientComponent.getMatcher();
        return getInstanceFilterMetadata().test(new InstanceWithMetadata<>(instance, null))
                && getRawUnfilteredIngredientsView(channel)
                .contains(instance, matcher.getExactMatchNoQuantityCondition());
    }

    public List<InstanceWithMetadata<T>> createUnfilteredIngredientsView(int channel) {
        List<InstanceWithMetadata<T>> enrichedIngredients = createStoredIngredientsView(channel);

        // Add all crafting option outputs
        enrichedIngredients.addAll(getCraftingOptionIngredients(channel));

        return enrichedIngredients;
    }

    /**
     * Create a view of the ingredients that are stored in the given channel, without crafting option outputs.
     * @param channel A channel id.
     * @return A new list of stored ingredients.
     */
    protected List<InstanceWithMetadata<T>> createStoredIngredientsView(int channel) {
        // Convert raw ingredients view to list
        List<InstanceWithMetadata<T>> enrichedIngredients = Lists.newArrayList();
        for (T persistedIngredient : getRawUnfilteredIngredientsView(channel)) {
            enrichedIngredients.add(new InstanceWithMetadata<>(persistedIngredient, null));
        }

        // Show the effect of clicks that the server has not confirmed yet
        this.predictions.apply(channel, enrichedIngredients);

        return enrichedIngredients;
    }

    /**
     * Get the outputs of all crafting options in the given channel.
     *
     * These are only determined again after the crafting options have changed, and not for every storage change,
     * as there can be far more crafting options than stored ingredients.
     *
     * @param channel A channel id.
     * @return The crafting option outputs. This list must not be modified.
     */
    protected List<InstanceWithMetadata<T>> getCraftingOptionIngredients(int channel) {
        List<InstanceWithMetadata<T>> ingredients = this.craftingOptionIngredients.get(channel);
        if (ingredients == null) {
            ingredients = Lists.newArrayList();
            Collection<HandlerWrappedTerminalCraftingOption<T>> craftingOptions = getCraftingOptions(channel);
            if (craftingOptions != null) {
                for (HandlerWrappedTerminalCraftingOption<T> craftingOption : craftingOptions) {
                    for (T output : getUniqueCraftingOptionOutputs(craftingOption.getCraftingOption())) {
                        ingredients.add(new InstanceWithMetadata<>(output, craftingOption));
                    }
                }
            }
            this.craftingOptionIngredients.put(channel, ingredients);
        }
        return ingredients;
    }

    /**
     * Get the crafting option outputs that should be shown in the given channel, in the order they are shown in.
     *
     * Like {@link #getCraftingOptionIngredients(int)}, these are kept across storage changes.
     * They are determined again when the crafting options change,
     * and when the user changes how ingredients are filtered or sorted.
     *
     * @param channel A channel id.
     * @param query The search query to filter by.
     * @param sorter The comparator to sort by, or null if no sorting should be applied.
     * @return The filtered and sorted crafting option outputs. This list must not be modified.
     */
    protected List<InstanceWithMetadata<T>> getFilteredCraftingOptionIngredients(
            int channel, IIngredientQuery<T> query, @Nullable Comparator<InstanceWithMetadata<T>> sorter) {
        List<Object> settings = getIngredientsViewSettings(channel);
        FilteredCraftingOptionIngredients<T> filtered = this.filteredCraftingOptionIngredients.get(channel);
        if (filtered == null || !filtered.settings().equals(settings)) {
            List<InstanceWithMetadata<T>> ingredients = filterIngredientsView(getCraftingOptionIngredients(channel), query);
            if (sorter != null) {
                sortIgnoringViolations(ingredients, sorter);
            }
            filtered = new FilteredCraftingOptionIngredients<>(settings, ingredients);
            this.filteredCraftingOptionIngredients.put(channel, filtered);
        }
        return filtered.ingredients();
    }

    /**
     * Get everything besides the ingredients themselves that determines which ingredients are shown
     * in the given channel, and in what order.
     * @param channel A channel id.
     * @return The search query, and the active filters and sorters of all buttons.
     */
    protected List<Object> getIngredientsViewSettings(int channel) {
        List<Object> settings = Lists.newArrayList();
        settings.add(getInstanceFilter(channel));
        for (ITerminalButton<?, ?, ?> button : this.buttons) {
            if (button instanceof TerminalButtonSort) {
                settings.add(((TerminalButtonSort<?>) button).getEffectiveSorter());
            } else if (button instanceof TerminalButtonFilterCrafting) {
                settings.add(((TerminalButtonFilterCrafting<?>) button).getEffectiveFilter());
                settings.add(((TerminalButtonFilterCrafting<?>) button).getEffectiveOrder());
            }
        }
        return settings;
    }

    /**
     * Apply the search query and the active filters to the given ingredients.
     * @param ingredientsView The ingredients to filter. This list is not modified.
     * @param query The search query to filter by.
     * @return A new list with the ingredients that should be shown.
     */
    protected List<InstanceWithMetadata<T>> filterIngredientsView(List<InstanceWithMetadata<T>> ingredientsView,
                                                                 IIngredientQuery<T> query) {
        return Lists.newArrayList(
                this.transformIngredientsView(ingredientsView.stream())
                        .filter(im -> query.test(im.getInstance()))
                        .filter(getInstanceFilterMetadata())
                        .collect(Collectors.toList()));
    }

    /**
     * Sort the given ingredients in-place.
     * @param ingredientsView The ingredients to sort.
     * @param sorter The comparator to sort by.
     */
    protected void sortIgnoringViolations(List<InstanceWithMetadata<T>> ingredientsView,
                                          Comparator<InstanceWithMetadata<T>> sorter) {
        try {
            ingredientsView.sort(sorter);
        } catch (IllegalArgumentException e) {
            // We deliberately ignore comparison violations
            // If this would cause issues, we'll need to do a deep-copy of all ingredients, which will impact performance
            // See https://github.com/CyclopsMC/IntegratedTerminals/issues/119
        }
    }

    public Collection<T> getUniqueCraftingOptionOutputs(ITerminalCraftingOption<T> craftingOption) {
        TreeSet<T> uniqueOutputs = Sets.newTreeSet(ingredientComponent.getMatcher());
        Iterator<T> it = craftingOption.getOutputs();
        while (it.hasNext()) {
            uniqueOutputs.add(it.next());
        }
        return uniqueOutputs;
    }

    protected List<InstanceWithMetadata<T>> getFilteredIngredientsView(int channel) {
        updateSortingPausedState(channel);
        if (this.predictions.removeExpired()) {
            this.lastChangeId++;
            // Predictions are applied to all channel views, so all of them have to be rebuilt
            this.filteredIngredientsViews.clear();
        }
        List<InstanceWithMetadata<T>> ingredientsView = filteredIngredientsViews.get(channel);
        if (ingredientsView == null) {
            IIngredientQuery<T> query = IIngredientQuery.parse(ingredientComponent, getInstanceFilter(channel));
            Comparator<InstanceWithMetadata<T>> sorter = getInstanceMetadataSorter();

            // The stored ingredients are filtered and sorted for every view, as they can change all the time.
            // The crafting option outputs only change rarely, so they are filtered and sorted once, and merged in.
            // The result is the same as filtering and sorting all of them together, but with many crafting options
            // this is the difference between a few and hundreds of thousands of comparisons per storage change.
            List<InstanceWithMetadata<T>> storedIngredients = filterIngredientsView(
                    createStoredIngredientsView(channel), query);
            List<InstanceWithMetadata<T>> craftableIngredients = getFilteredCraftingOptionIngredients(
                    channel, query, sorter);

            List<InstanceWithMetadata<T>> pausedOrder = this.sortingPaused
                    ? lastFilteredIngredientsViews.get(channel) : null;
            if (pausedOrder == null && sorter != null) {
                sortIgnoringViolations(storedIngredients, sorter);
                ingredientsView = TerminalStorageIngredientViews.mergeSorted(
                        storedIngredients, craftableIngredients, sorter);
            } else {
                ingredientsView = Lists.newArrayListWithCapacity(
                        storedIngredients.size() + craftableIngredients.size());
                ingredientsView.addAll(storedIngredients);
                ingredientsView.addAll(craftableIngredients);
                if (pausedOrder != null) {
                    try {
                        // Sorting is paused, so keep the positions of the previously shown ingredients
                        sortByPreviousOrder(ingredientsView, pausedOrder, sorter);
                    } catch (IllegalArgumentException e) {
                        // We deliberately ignore comparison violations, see sortIgnoringViolations
                    }
                }
            }

            filteredIngredientsViews.put(channel, ingredientsView);
            lastFilteredIngredientsViews.put(channel, ingredientsView);
        }

        // Look up the selected instance again if this view has changed since it was selected
        if (this.activeSlotOutdated && channel == this.activeChannel) {
            restoreActiveInstance(ingredientsView);
        }

        return ingredientsView;
    }

    /**
     * Sort the given ingredients view based on the order of a previously shown ingredients view.
     *
     * Ingredients that were present in the previous view keep their position, independent of their quantity,
     * while new ingredients are appended at the end.
     *
     * @param ingredientsView The ingredients view to sort in-place.
     * @param previousView A previously shown ingredients view.
     * @param sorter An optional sorter that is used for ordering the new ingredients.
     */
    protected void sortByPreviousOrder(List<InstanceWithMetadata<T>> ingredientsView,
                                       List<InstanceWithMetadata<T>> previousView,
                                       @Nullable Comparator<InstanceWithMetadata<T>> sorter) {
        IIngredientMatcher<T, M> matcher = this.ingredientComponent.getMatcher();

        // Determine the position of all previously shown ingredients, while ignoring their quantities.
        // Crafting options are taken into account as well,
        // as an ingredient can be shown both as a stored ingredient and as a crafting option.
        // Crafting option outputs are the very same objects in consecutive views as long as the crafting options
        // do not change (see getCraftingOptionIngredients), so their positions are looked up by identity.
        // This avoids copying and comparing all of them, as there can be far more of them than stored ingredients.
        Map<InstanceWithMetadata<T>, Integer> previousPositions = new TreeMap<>(
                InstanceWithMetadata.createComparator(matcher));
        Map<InstanceWithMetadata<T>, Integer> previousCraftingOptionPositions = new IdentityHashMap<>();
        int position = 0;
        for (InstanceWithMetadata<T> instanceWithMetadata : previousView) {
            if (instanceWithMetadata.getCraftingOption() == null) {
                previousPositions.putIfAbsent(withoutQuantity(instanceWithMetadata), position);
            } else {
                previousCraftingOptionPositions.put(instanceWithMetadata, position);
            }
            position++;
        }

        // Assign the previous positions to the current ingredients, new ingredients are placed at the end.
        Map<InstanceWithMetadata<T>, Integer> positions = new IdentityHashMap<>();
        boolean comparePreviousCraftingOptions = false;
        for (InstanceWithMetadata<T> instanceWithMetadata : ingredientsView) {
            Integer previousPosition = instanceWithMetadata.getCraftingOption() == null
                    ? null : previousCraftingOptionPositions.get(instanceWithMetadata);
            if (previousPosition == null) {
                if (instanceWithMetadata.getCraftingOption() != null && !comparePreviousCraftingOptions) {
                    // The crafting options have changed since the previous view,
                    // so their outputs are new objects that have to be compared to the previous ones after all.
                    comparePreviousCraftingOptions = true;
                    position = 0;
                    for (InstanceWithMetadata<T> previousInstanceWithMetadata : previousView) {
                        if (previousInstanceWithMetadata.getCraftingOption() != null) {
                            previousPositions.putIfAbsent(withoutQuantity(previousInstanceWithMetadata), position);
                        }
                        position++;
                    }
                }
                previousPosition = previousPositions.get(withoutQuantity(instanceWithMetadata));
            }
            positions.put(instanceWithMetadata, previousPosition != null ? previousPosition : Integer.MAX_VALUE);
        }

        Comparator<InstanceWithMetadata<T>> effectiveSorter = sorter != null
                ? sorter : InstanceWithMetadata.createComparator(matcher);
        ingredientsView.sort(Comparator
                .<InstanceWithMetadata<T>>comparingInt(positions::get)
                .thenComparing(effectiveSorter));
    }

    /**
     * Create a copy of the given ingredient with a fixed quantity,
     * so that it can be used as a quantity-independent key.
     * @param instanceWithMetadata An ingredient with metadata.
     * @return A quantity-independent copy.
     */
    protected InstanceWithMetadata<T> withoutQuantity(InstanceWithMetadata<T> instanceWithMetadata) {
        return new InstanceWithMetadata<>(this.ingredientComponent.getMatcher()
                .withQuantity(instanceWithMetadata.getInstance(), 1), instanceWithMetadata.getCraftingOption());
    }

    protected Stream<InstanceWithMetadata<T>> transformIngredientsView(Stream<InstanceWithMetadata<T>> ingredientStream) {
        return ingredientStream;
    }

    @Override
    public List<TerminalStorageSlotIngredient<T, M>> getSlots(int channel, int offset, int limit) {
        List<InstanceWithMetadata<T>> ingredients = getFilteredIngredientsView(channel);
        int size = ingredients.size();
        if (offset >= size) {
            return Lists.newArrayList();
        }
        return ingredients.subList(offset, Math.min(offset + limit, size)).stream()
                .map(instanceWithMetadata -> {
                    T instance = instanceWithMetadata.getInstance();
                    HandlerWrappedTerminalCraftingOption<T> craftingOption = instanceWithMetadata.getCraftingOption();
                    if (craftingOption == null) {
                        return new TerminalStorageSlotIngredient<>(ingredientComponentViewHandler, instance);
                    } else {
                        return new TerminalStorageSlotIngredientCraftingOption<>(ingredientComponentViewHandler, instance, craftingOption);
                    }
                })
                .collect(Collectors.toList());
    }

    @Override
    public boolean isEnabled() {
        return this.enabled;
    }

    public Optional<T> getSlotInstance(int channel, int index) {
        return getSlot(channel, index).map(TerminalStorageSlotIngredient::getInstance);
    }

    public Optional<TerminalStorageSlotIngredient<T, M>> getSlot(int channel, int index) {
        if (index >= 0) {
            List<TerminalStorageSlotIngredient<T, M>> lastSlots = getSlots(channel, index, 1);
            if (!lastSlots.isEmpty()) {
                return Optional.of(lastSlots.get(0));
            }
        }
        return Optional.empty();
    }

    @Override
    public int getSlotCount(int channel) {
        return getFilteredIngredientsView(channel).size();
    }

    @Override
    public String getStatus(int channel) {
        return String.format(Locale.ROOT, "%,d / %,d", getTotalQuantity(channel), getMaxQuantity(channel));
    }

    /**
     * Receiver an ingredients change event.
     * @param channel A channel id.
     * @param changeType A change type.
     * @param ingredients A list of changed ingredients.
     * @param enabled If this tab is enabled.
     */
    public synchronized void onChange(int channel, IIngredientComponentStorageObservable.Change changeType,
                                      IngredientArrayList<T, M> ingredients, boolean enabled) {
        this.lastChangeId++;

        boolean wasEnabled = this.enabled;
        this.enabled = enabled || this.craftingOptions.containsKey(channel);
        if (channel != IPositionedAddonsNetwork.WILDCARD_CHANNEL) {
            this.channels.add(channel);
            updateWildcardViewAlias();
        }

        // Remember the selected instance, as this change event might change its position or quantity.
        // This has to happen before the ingredients are changed below, and for the wildcard channel as well,
        // as the wildcard view can share its ingredients with this channel.
        rememberActiveInstance(channel);
        if (channel != IPositionedAddonsNetwork.WILDCARD_CHANNEL) {
            rememberActiveInstance(IPositionedAddonsNetwork.WILDCARD_CHANNEL);
        }

        // Calculate quantity-diff
        long quantity = 0;
        IIngredientMatcher<T, M> matcher = ingredients.getComponent().getMatcher();
        for (T ingredient : ingredients) {
            try {
                quantity = Math.addExact(quantity, matcher.getQuantity(ingredient));
            } catch (ArithmeticException e) {
                quantity = Long.MAX_VALUE; // If we had an overflow, we're already at max quantity.
            }
            if (quantity == Long.MAX_VALUE) {
                break;
            }
        }
        if (changeType != IIngredientComponentStorageObservable.Change.ADDITION) {
            quantity = -quantity;
        }
        long newQuantity = totalQuantities.get(channel) + quantity;
        totalQuantities.put(channel, newQuantity);

        // Confirm the predictions that this change covers.
        // This is deliberately skipped for the wildcard channel, as that one is a copy of this same change.
        if (channel != IPositionedAddonsNetwork.WILDCARD_CHANNEL
                && this.predictions.consume(ingredients,
                        changeType == IIngredientComponentStorageObservable.Change.ADDITION)) {
            // Predictions are applied to all channel views, so all of them have to be rebuilt
            this.filteredIngredientsViews.clear();
        }

        // Apply diff, unless the wildcard view is aliased to the channel that applies it itself
        IIngredientCollapsedCollectionMutable<T, M> rawPersistedIngredients = getRawUnfilteredIngredientsView(channel);
        if (channel != IPositionedAddonsNetwork.WILDCARD_CHANNEL || !isWildcardViewAliased()) {
            IngredientCollectionDiff<T, M> diff = new IngredientCollectionDiff<>(
                    changeType == IIngredientComponentStorageObservable.Change.ADDITION ? ingredients : null,
                    changeType == IIngredientComponentStorageObservable.Change.DELETION ? ingredients : null,
                    false);
            IngredientCollectionDiffHelpers.applyDiff(ingredientComponent, diff, rawPersistedIngredients);
        }

        // Apply the change to the wildcard channel as well.
        // This happens after the diff above, because an aliased wildcard view shares this channel's
        // collection, and it rebuilds its filtered view from that collection as it goes.
        if (channel != IPositionedAddonsNetwork.WILDCARD_CHANNEL) {
            onChange(IPositionedAddonsNetwork.WILDCARD_CHANNEL, changeType, ingredients, enabled);
        }

        // Persist changes
        // The view is only rebuilt when it is needed again, which is also when the selected instance is looked up
        // again. Many change events can arrive in between two frames, and rebuilding the view for each of them
        // can take longer than it takes for the next event to arrive when there are many ingredients.
        resetFilteredIngredientsViews(channel, false);

        // Re-init screen if the tab was not yet enabled
        if (!wasEnabled && enabled) {
            this.container.screen.init();
        }
    }

    /**
     * Remember which instance is selected, right before the ingredients view of the given channel is invalidated
     * by a change that the user did not cause, as such a change might change its position or quantity.
     *
     * The instance is looked up again by {@link #restoreActiveInstance(List)} once that view is rebuilt.
     * This does nothing if no slot is selected in the given channel,
     * or if the selected instance has been remembered already.
     *
     * @param channel The channel of the ingredients view that is about to be invalidated.
     */
    protected void rememberActiveInstance(int channel) {
        if (this.activeSlotId >= 0 && this.activeChannel == channel && !this.activeSlotOutdated) {
            // This is the view the slot was selected in, unless the user has changed it in the meantime
            List<InstanceWithMetadata<T>> ingredientsView = getFilteredIngredientsView(channel);
            // Obtaining the view can restore the selected instance, so the active slot is checked again
            if (!this.activeSlotOutdated && this.activeSlotId >= 0 && this.activeSlotId < ingredientsView.size()) {
                this.rememberedActiveInstance = ingredientsView.get(this.activeSlotId).getInstance();
                this.activeSlotOutdated = true;
            }
        }
    }

    /**
     * Look up the instance that was remembered by {@link #rememberActiveInstance(int)} again,
     * and update the active slot and its quantity to it.
     * @param ingredientsView The current ingredients view of the active channel.
     */
    protected void restoreActiveInstance(List<InstanceWithMetadata<T>> ingredientsView) {
        if (this.activeSlotOutdated) {
            T instance = this.rememberedActiveInstance;
            this.activeSlotOutdated = false;
            this.rememberedActiveInstance = null;

            // If this becomes a performance bottleneck, we could search _around_ the previous position.
            this.activeSlotId = findSlotId(ingredientsView, instance);
            this.activeSlotQuantity = this.activeSlotId < 0 ? 0 : Math.min(this.activeSlotQuantity,
                    Helpers.castSafe(this.ingredientComponent.getMatcher()
                            .getQuantity(ingredientsView.get(this.activeSlotId).getInstance())));
        }
    }

    /**
     * Make sure that the active slot refers to the current ingredients view of the active channel.
     * This has to be called before the active slot or its quantity are read or changed.
     */
    protected void updateActiveSlot() {
        if (this.activeSlotOutdated) {
            // Obtaining the view restores the selected instance
            getFilteredIngredientsView(this.activeChannel);
        }
    }

    public synchronized void addCraftingOptions(int channel, List<HandlerWrappedTerminalCraftingOption<T>> craftingOptions,
                                                boolean reset, boolean firstChannel) {
        // Remember the selected instance, as this change event might change its position or quantity.
        rememberActiveInstance(channel);

        // Apply the change to the wildcard channel as well
        if (channel != IPositionedAddonsNetwork.WILDCARD_CHANNEL) {
            addCraftingOptions(IPositionedAddonsNetwork.WILDCARD_CHANNEL, craftingOptions, reset && firstChannel, firstChannel);
        }

        boolean wasEnabled = this.enabled;
        this.enabled = true;
        if (channel != IPositionedAddonsNetwork.WILDCARD_CHANNEL) {
            this.channels.add(channel);
            updateWildcardViewAlias();
        }
        Collection<HandlerWrappedTerminalCraftingOption<T>> existingOptions = this.craftingOptions.get(channel);
        if (existingOptions == null || reset) {
            this.craftingOptions.put(channel, Lists.newArrayList(craftingOptions));
        } else {
            existingOptions.addAll(craftingOptions);
        }

        // Persist changes
        this.craftingOptionIngredients.remove(channel);
        this.filteredCraftingOptionIngredients.remove(channel);
        resetFilteredIngredientsViews(channel, false);

        // Re-init screen if the tab was not yet enabled
        if (!wasEnabled && enabled) {
            this.container.screen.init();
        }
    }

    protected int findActiveSlotId(int channel, T instance) {
        return findSlotId(getFilteredIngredientsView(channel), instance);
    }

    /**
     * Find the slot that shows the given instance.
     * @param ingredientsView An ingredients view.
     * @param instance An instance, its quantity is ignored.
     * @return The position of the first ingredient in the given view that is equal to the given instance,
     *         or -1 if there is none.
     */
    protected int findSlotId(List<InstanceWithMetadata<T>> ingredientsView, T instance) {
        IIngredientMatcher<T, M> matcher = this.ingredientComponent.getMatcher();
        int slot = 0;
        M matchCondition = matcher.getExactMatchNoQuantityCondition();
        for (InstanceWithMetadata<T> instanceWithMetadata : ingredientsView) {
            if (matcher.matches(instanceWithMetadata.getInstance(), instance, matchCondition)) {
                return slot;
            }
            slot++;
        }
        return -1;
    }

    /**
     * Called by the server when a (remainder) active storage ingredient needs to be set.
     * @param channel The channel.
     * @param activeInstance The active instance.
     */
    public synchronized void handleActiveIngredientUpdate(int channel, T activeInstance) {
        updateActiveSlot();

        IIngredientMatcher<T, M> matcher = this.ingredientComponent.getMatcher();
        this.activeChannel = channel;
        if (!matcher.isEmpty(activeInstance)) {
            this.activeSlotId = findActiveSlotId(channel, activeInstance);
            Optional<T> slotIngredient = getSlotInstance(channel, this.activeSlotId);
            this.activeSlotQuantity += slotIngredient
                    .map(t -> Helpers.castSafe(matcher.getQuantity(activeInstance)))
                    .orElse(0);
        }
    }

    /**
     * Get the total maximum allowed quantity in the given channel.
     * @param channel A channel id.
     * @return The max quantity.
     */
    public long getMaxQuantity(int channel) {
        // Take the sum of all channels when requesting wildcard channel
        if (channel == IPositionedAddonsNetwork.WILDCARD_CHANNEL) {
            return Arrays.stream(getChannels()).mapToLong(this::getMaxQuantity).sum();
        }
        return maxQuantities.get(channel);
    }

    /**
     * Set the max quantity in the given channel.
     * @param channel A channel id.
     * @param maxQuantity The new max quantity.
     */
    public void setMaxQuantity(int channel, long maxQuantity) {
        this.maxQuantities.put(channel, maxQuantity);
    }

    /**
     * Get the total instance quantities in the given channel.
     * @param channel A channel id.
     * @return The total quantity.
     */
    public long getTotalQuantity(int channel) {
        return totalQuantities.get(channel);
    }

    @Override
    public int[] getChannels() {
        int[] channels = this.channels.toIntArray();
        Arrays.sort(channels);
        return channels;
    }

    @Override
    public void resetActiveSlot() {
        this.activeSlotId = -1;
        this.activeSlotQuantity = 0;
        this.activeChannel = -2;
        this.activeSlotOutdated = false;
        this.rememberedActiveInstance = null;
    }

    @Override
    public boolean handleClick(AbstractContainerMenu container, int channel, int hoveringStorageSlot, int mouseButton,
                               boolean hasClickedOutside, boolean hasClickedInStorage, int hoveredContainerSlot,
                               boolean isQuickMove) {
        updateActiveSlot();
        this.activeChannel = channel;

        IIngredientMatcher<T, M> matcher = ingredientComponent.getMatcher();
        Optional<TerminalStorageSlotIngredient<T, M>> hoveringStorageSlotObject = getSlot(channel, hoveringStorageSlot);
        Optional<T> hoveringStorageInstance = hoveringStorageSlotObject.map(TerminalStorageSlotIngredient::getInstance);
        boolean validHoveringStorageSlot = hoveringStorageInstance.isPresent();
        boolean isCraftingOption = hoveringStorageSlotObject.isPresent() && hoveringStorageSlotObject.get() instanceof TerminalStorageSlotIngredientCraftingOption;
        IIngredientComponentTerminalStorageHandler<T, M> viewHandler = this.getViewHandler();
        boolean shift = MinecraftHelpers.isShifted();
        boolean transferFullSelection = true;

        Player player = Minecraft.getInstance().player;
        boolean initiateCraftingOption = false;
        if (mouseButton == 0 || mouseButton == 1 || mouseButton == 2) {
            TerminalClickType clickType = null;
            long moveQuantity = this.activeSlotQuantity;
            long movePlayerQuantity = 0;
            boolean reset = false; // So that a reset occurs after the packet is sent
            if (validHoveringStorageSlot && container.getCarried().isEmpty() && activeSlotId < 0) {
                if (isCraftingOption) {
                    // Craft
                    initiateCraftingOption = true;
                } else {
                    if (shift) {
                        // Quick move single or max quantity from storage to player
                        clickType = mouseButton == 2 ? TerminalClickType.STORAGE_QUICK_MOVE_INCREMENTAL : TerminalClickType.STORAGE_QUICK_MOVE;
                    } else {
                        // Pick up
                        this.activeSlotId = hoveringStorageSlot;
                        this.activeSlotQuantity = Math.min((int) ingredientComponent.getMatcher()
                                        .getQuantity(hoveringStorageInstance.orElse(matcher.getEmptyInstance())),
                                viewHandler.getInitialInstanceMovementQuantity());
                        if (mouseButton == 1) {
                            this.activeSlotQuantity = (int) Math.ceil((double) this.activeSlotQuantity / 2);
                        } else if (mouseButton == 2) {
                            this.activeSlotQuantity = 1;
                        }
                    }
                }
            } else if (hoveredContainerSlot >= 0 && !container.getSlot(hoveredContainerSlot).getItem().isEmpty() && isQuickMove) {
                // Quick move max quantity from player to storage
                clickType = mouseButton == 2 ? TerminalClickType.PLAYER_QUICK_MOVE_INCREMENTAL : TerminalClickType.PLAYER_QUICK_MOVE;
            } else if (hasClickedInStorage && !container.getCarried().isEmpty()) {
                // Move into storage
                clickType = TerminalClickType.PLAYER_PLACE_STORAGE;
                if (mouseButton == 0) {
                    movePlayerQuantity = viewHandler.getActivePlayerStackQuantity(player.getInventory(), container);
                } else if (mouseButton == 1) {
                    movePlayerQuantity = viewHandler.getIncrementalInstanceMovementQuantity();
                } else {
                    movePlayerQuantity = (int) Math.ceil((double) viewHandler.getActivePlayerStackQuantity(player.getInventory(), container) / 2);
                }
                viewHandler.drainActivePlayerStackQuantity(player.getInventory(), container, movePlayerQuantity);
                resetActiveSlot();
            } else if (activeSlotId >= 0) {
                // We have a storage slot selected
                if (hasClickedOutside) {
                    // Throw
                    clickType = TerminalClickType.STORAGE_PLACE_WORLD;
                    reset = true;
                } else if (hoveredContainerSlot >= 0) {
                    // Insert into player inventory
                    clickType = TerminalClickType.STORAGE_PLACE_PLAYER;
                    if (mouseButton == 0) {
                        reset = true;
                        moveQuantity = this.activeSlotQuantity;
                    } else if (mouseButton == 1) {
                        transferFullSelection = false;
                        moveQuantity = viewHandler.getIncrementalInstanceMovementQuantity();
                    } else {
                        transferFullSelection = false;
                        moveQuantity = (int) Math.ceil((double) this.activeSlotQuantity / 2);
                    }
                    this.activeSlotQuantity -= moveQuantity;
                } else if (hasClickedInStorage) {
                    if ((mouseButton == 0 || mouseButton == 2) && this.activeSlotId == hoveringStorageSlot) {
                        // Increase the active quantity
                        this.activeSlotQuantity = (int) Math.min(ingredientComponent.getMatcher().getQuantity(hoveringStorageInstance.get()),
                                this.activeSlotQuantity + (shift ? viewHandler.getInitialInstanceMovementQuantity()
                                        : viewHandler.getIncrementalInstanceMovementQuantity()));
                    } else if (mouseButton == 1) {
                        // Decrease active quantity
                        this.activeSlotQuantity = Math.max(0, this.activeSlotQuantity - (shift ? viewHandler.getInitialInstanceMovementQuantity()
                                : viewHandler.getIncrementalInstanceMovementQuantity()));
                        if (this.activeSlotQuantity == 0) {
                            activeSlotId = -1;
                        }
                    } else {
                        // Deselect slot
                        resetActiveSlot();
                    }
                } else {
                    // Deselect slot
                    resetActiveSlot();
                }

                if (moveQuantity == 0) {
                    activeSlotId = -1;
                }
            }
            if (initiateCraftingOption) {
                ContainerTerminalStorageBase<?> containerTerminalStorage = ((ContainerTerminalStorageBase<?>) container);
                CraftingOptionGuiData<T, M, ?> craftingOptionData = new CraftingOptionGuiData(ingredientComponent, this.getName().toString(), channel,
                        ((TerminalStorageSlotIngredientCraftingOption<T, M>) hoveringStorageSlotObject.get()).getCraftingOption(), 1, null,
                        containerTerminalStorage.getLocation(), containerTerminalStorage.getLocationInstance());
                if (shift) {
                    containerTerminalStorage.sendOpenCraftingPlanGuiPacketToServer(player.level().registryAccess(), craftingOptionData);
                } else {
                    containerTerminalStorage.sendOpenCraftingJobAmountGuiPacketToServer(player.level().registryAccess(), craftingOptionData);
                }
            } else if (clickType != null) {
                T activeInstance = matcher.getEmptyInstance();
                if (activeSlotId >= 0) {
                    TerminalStorageSlotIngredient<T, M> slot = getSlots(channel, activeSlotId, 1).stream().findFirst().orElse(null);
                    if (slot != null) {
                        activeInstance = matcher.withQuantity(slot.getInstance(), moveQuantity);
                    }
                }
                // Predict before sending, so that the server is told which container slots we changed.
                // It can only correct a wrong prediction for slots that it knows we changed,
                // as it sends us the slots that changed for it, which are not always the same ones.
                int clickId = ++this.lastClickId;
                List<ItemStack> containerBefore = ContainerHelpers.copyContents(container);
                try {
                    predictClick(clickId, container, clickType, channel,
                            hoveringStorageInstance.orElse(matcher.getEmptyInstance()),
                            hoveredContainerSlot, activeInstance, transferFullSelection);
                } catch (Exception e) {
                    // Predicting runs the ingredient component's own movement logic, which may not expect this.
                    // The click itself must still reach the server, so it is only shown later instead of not at all.
                    IntegratedTerminals.clog(Level.WARN, "Could not predict a storage terminal click: " + e);
                }
                TerminalStorageLatencySimulation.sendToServer(new TerminalStorageIngredientSlotClickPacket<>(
                        player.level().registryAccess(),
                        this.getName().toString(), ingredientComponent, clickType, channel,
                        hoveringStorageInstance.orElse(matcher.getEmptyInstance()),
                        hoveredContainerSlot, movePlayerQuantity, activeInstance, transferFullSelection,
                        ContainerHelpers.getChangedContents(containerBefore, container), clickId));
                if (reset) {
                    resetActiveSlot();
                }
                return true;
            }
        }

        return false;
    }

    /**
     * Show the effect of the given click before the server has confirmed it.
     *
     * The server remains the only source of truth: predictions are shown on top of the server-sent state,
     * and are dropped again as soon as the server has sent a change for the predicted instance.
     * A prediction that the server does not confirm expires by itself.
     *
     * @param container The active container.
     * @param clickType The click that was sent to the server.
     * @param channel The active channel.
     * @param hoveringStorageInstance The storage instance that is being hovered.
     * @param hoveredContainerSlot The container slot id that is being hovered. -1 if none.
     * @param activeInstance The selected storage instance, with the quantity that is being moved.
     * @param transferFullSelection If the selected stack should be moved fully.
     */
    protected void predictClick(int clickId, AbstractContainerMenu container, TerminalClickType clickType, int channel,
                                T hoveringStorageInstance, int hoveredContainerSlot, T activeInstance,
                                boolean transferFullSelection) {
        if (!GeneralConfig.guiStoragePredictInteractions) {
            return;
        }

        IIngredientMatcher<T, M> matcher = this.ingredientComponent.getMatcher();
        IIngredientComponentTerminalStorageHandler<T, M> viewHandler = getViewHandler();
        switch (clickType) {
            case STORAGE_QUICK_MOVE:
            case STORAGE_QUICK_MOVE_INCREMENTAL: {
                T requested = clickType == TerminalClickType.STORAGE_QUICK_MOVE
                        ? hoveringStorageInstance
                        : matcher.withQuantity(hoveringStorageInstance, Math.min(
                                viewHandler.getIncrementalInstanceMovementQuantity(),
                                matcher.getQuantity(hoveringStorageInstance)));
                addPrediction(clickId, channel, viewHandler.predictInsertMaxIntoContainer(container, 0, 4 * 9,
                        requested, getPredictedQuantity(channel, requested)), false);
                break;
            }
            case STORAGE_PLACE_PLAYER:
                addPrediction(clickId, channel, viewHandler.predictInsertIntoContainer(container,
                        hoveredContainerSlot, activeInstance, transferFullSelection,
                        getPredictedQuantity(channel, activeInstance)), false);
                break;
            case PLAYER_QUICK_MOVE:
            case PLAYER_QUICK_MOVE_INCREMENTAL:
                // Whether the storage accepts this depends on position filters, on the free space per
                // position, and on the network's transfer rate, none of which the client knows,
                // so this is the prediction that is most likely to expect too much.
                // The server reports what it really accepted, which corrects that within one round trip.
                addPrediction(clickId, channel, viewHandler.predictExtractMaxFromContainerSlot(container,
                        hoveredContainerSlot, Minecraft.getInstance().player.getInventory(),
                        clickType == TerminalClickType.PLAYER_QUICK_MOVE
                                ? -1 : viewHandler.getIncrementalInstanceMovementQuantity()), true);
                break;
            case STORAGE_PLACE_WORLD:
            case PLAYER_PLACE_STORAGE:
                // Nothing to predict: the thrown instance leaves the storage in one piece or not at all,
                // and the instance placed from the cursor is drained client-side already.
                break;
        }
    }

    protected synchronized void addPrediction(int clickId, int channel, T instance, boolean addition) {
        if (!this.ingredientComponent.getMatcher().isEmpty(instance)) {
            // Remember the selected instance, as this change might change its position or quantity.
            rememberActiveInstance(channel);

            this.predictions.add(clickId, channel, instance, addition);
            this.lastChangeId++;
            // Predictions are applied to all channel views, so all of them have to be rebuilt.
            // The sorting order that is kept while sorting is paused is deliberately not reset,
            // just like for the changes that are sent by the server.
            this.filteredIngredientsViews.clear();
        }
    }

    /**
     * Called by the server to report what one of our clicks really moved,
     * so that a prediction that expected more can be cut down without waiting for it to expire.
     * @param clickId The click that was reported on.
     * @param movedQuantity The quantity that the click moved.
     */
    public synchronized void handleClickResult(int clickId, long movedQuantity) {
        if (this.predictions.reconcile(clickId, movedQuantity)) {
            this.lastChangeId++;
            // Remember the selected instance, as this change might change its position or quantity.
            rememberActiveInstance(this.activeChannel);
            this.filteredIngredientsViews.clear();
        }
    }

    /**
     * @param channel A channel id.
     * @param instance An instance.
     * @return The quantity of the given instance that is currently being shown, predictions included.
     */
    protected long getPredictedQuantity(int channel, T instance) {
        return Math.max(0, getRawUnfilteredIngredientsView(channel).getQuantity(instance)
                + this.predictions.getDelta(channel, instance));
    }

    @Override
    public boolean handleScroll(AbstractContainerMenu container, int channel, int hoveringStorageSlot, double delta,
                                boolean hasClickedOutside, boolean hasClickedInStorage, int hoveredContainerSlot) {
        updateActiveSlot();
        this.activeChannel = channel;

        Optional<TerminalStorageSlotIngredient<T, M>> hoveringStorageSlotObject = getSlot(channel, hoveringStorageSlot);
        Optional<T> hoveringStorageInstance = hoveringStorageSlotObject.map(TerminalStorageSlotIngredient::getInstance);
        boolean validHoveringStorageSlot = hoveringStorageInstance.isPresent();
        boolean isCraftingOption = hoveringStorageSlotObject.isPresent() && hoveringStorageSlotObject.get() instanceof TerminalStorageSlotIngredientCraftingOption;
        IIngredientComponentTerminalStorageHandler<T, M> viewHandler = this.getViewHandler();
        boolean shift = MinecraftHelpers.isShifted();

        boolean increment = delta < 0;
        if (hasClickedInStorage && validHoveringStorageSlot && !isCraftingOption) {
            // Select the current slot if none is selected
            if (activeSlotId < 0) {
                this.activeSlotId = hoveringStorageSlot;
                this.activeSlotQuantity = 0;
            }

            // Only change quantity if hovering over the selected slot
            if (this.activeSlotId == hoveringStorageSlot) {
                if (increment) {
                    // Increase the active quantity
                    this.activeSlotQuantity = (int) Math.min(ingredientComponent.getMatcher().getQuantity(hoveringStorageInstance.get()),
                            this.activeSlotQuantity + (shift ? viewHandler.getInitialInstanceMovementQuantity()
                                    : viewHandler.getIncrementalInstanceMovementQuantity()));
                } else {
                    // Decrease active quantity
                    this.activeSlotQuantity = Math.max(0, this.activeSlotQuantity - (shift ? viewHandler.getInitialInstanceMovementQuantity()
                            : viewHandler.getIncrementalInstanceMovementQuantity()));
                    if (this.activeSlotQuantity == 0) {
                        activeSlotId = -1;
                    }
                }
            }
        }

        return false;
    }

    @Override
    public int getActiveSlotId() {
        updateActiveSlot();
        return this.activeSlotId;
    }

    @Override
    public int getActiveSlotQuantity() {
        updateActiveSlot();
        return this.activeSlotQuantity;
    }

    @Override
    public void setActiveSlotQuantity(int quantity) {
        updateActiveSlot();
        this.activeSlotQuantity = quantity;
        if (quantity == 0) {
            this.activeSlotId = -1;
        }
    }

    @Override
    public List<ITerminalButton<?, ?, ?>> getButtons() {
        return this.buttons;
    }

    @Nullable
    public Comparator<T> getInstanceSorter() {
        Comparator<T> sorter = null;

        // Chain all effective sorters from buttons of type TerminalButtonSort
        for (ITerminalButton<?, ?, ?> button : this.buttons) {
            if (button instanceof TerminalButtonSort) {
                Comparator<T> partSorter = ((TerminalButtonSort<T>) button).getEffectiveSorter();
                if (partSorter != null) {
                    if (sorter == null) {
                        sorter = partSorter;
                    } else {
                        sorter = sorter.thenComparing(partSorter);
                    }
                }
            }
        }

        if (sorter != null) {
            // Make comparators 0-equals-safe
            sorter = sorter.thenComparing(ingredientComponent.getMatcher());
        }

        return sorter;
    }

    /**
     * The effective sorter for the shown ingredients,
     * which combines the grouping of stored and craftable ingredients with {@link #getInstanceSorter()}.
     *
     * Grouping always takes precedence over the active instance sorters.
     *
     * @return The comparator that should be used for sorting, or null if no sorting should be applied.
     */
    @Nullable
    public Comparator<InstanceWithMetadata<T>> getInstanceMetadataSorter() {
        Comparator<InstanceWithMetadata<T>> sorter = getCraftingOrder();

        Comparator<T> instanceSorter = getInstanceSorter();
        if (instanceSorter != null) {
            Comparator<InstanceWithMetadata<T>> instanceSorterMetadata = InstanceWithMetadata
                    .createComparator(instanceSorter);
            sorter = sorter == null ? instanceSorterMetadata : sorter.thenComparing(instanceSorterMetadata);
        }

        return sorter;
    }

    @Override
    public ITerminalRowColumnProvider getRowColumnProvider() {
        for (ITerminalButton<?, ?, ?> button : this.buttons) {
            if (button instanceof TerminalButtonScaleGui) {
                return ((TerminalButtonScaleGui<?>) button).getRowColumnProvider();
            }
        }
        throw new IllegalStateException("Could not find a TerminalButtonScaleGui registered on storage tab " + this.getName());
    }

    @Override
    public void onCommonSlotRender(AbstractContainerScreen gui, GuiGraphics guiGraphics, ContainerScreenTerminalStorage.DrawLayer layer, float partialTick,
                                   int x, int y, int mouseX, int mouseY, int slot, ITerminalStorageTabCommon tabCommon) {
        TerminalStorageTabIngredientComponentCommon tab = (TerminalStorageTabIngredientComponentCommon) tabCommon;

        if (slot >= tab.getVariableSlotNumberStart() && slot < tab.getVariableSlotNumberEnd()) {
            List<Component> errors = Lists.newArrayList();
            errors.addAll(tab.getGlobalErrors());
            errors.addAll(tab.getLocalErrors(slot));

            if (!errors.isEmpty()) {
                if (layer == ContainerScreenTerminalStorage.DrawLayer.BACKGROUND) {
                    Images.ERROR.draw(guiGraphics, x + 2, y + 2);
                } else {
                    if (RenderHelpers.isPointInRegion(x, y, GuiHelpers.SLOT_SIZE, GuiHelpers.SLOT_SIZE, mouseX, mouseY)) {
                        GuiHelpers.drawTooltip(gui, guiGraphics.pose(), errors.stream()
                                .map(Component::getString)
                                .map(s -> StringHelpers.splitLines(s, L10NHelpers.MAX_TOOLTIP_LINE_LENGTH,
                                        ChatFormatting.RED.toString()))
                                .flatMap(List::stream)
                                .map(Component::literal)
                                .collect(Collectors.toList()), x - gui.getGuiLeft() + 10, y - gui.getGuiTop());
                    }
                }
            }
        }
    }

    protected IIngredientComponentTerminalStorageHandler<T, M> getViewHandler() {
        return this.ingredientComponentViewHandler;
    }

    @Override
    public boolean isSlotValidForDraggingInto(int channel, Slot slot) {
        IIngredientComponentTerminalStorageHandler<T, M> viewHandler = getViewHandler();

        ItemStack stack = slot.getItem();
        if (!viewHandler.isInstance(stack)) {
            return false;
        }

        T stackInstance = viewHandler.getInstance(stack);
        Optional<T> activeInstance = getSlotInstance(channel, getActiveSlotId());
        IIngredientMatcher<T, M> matcher = ingredientComponent.getMatcher();
        if (!activeInstance.isPresent() ||
                (!matcher.isEmpty(stackInstance) &&
                        !matcher.matches(stackInstance, activeInstance.get(), matcher.getExactMatchNoQuantityCondition()))
                || matcher.getQuantity(stackInstance) == viewHandler.getMaxQuantity(stack)) {
            return false;
        }

        return true;
    }

    @Override
    public int computeDraggingQuantity(Set<Slot> dragSlots, int dragMode, ItemStack stack, int quantity) {
        int instanceQuantity = 0;
        switch (dragMode) {
            case 0:
                instanceQuantity = Mth.floor((float)quantity / (float)dragSlots.size());
                break;
            case 1:
                instanceQuantity = getViewHandler().getIncrementalInstanceMovementQuantity();
                break;
            case 2:
                instanceQuantity = Helpers.castSafe(getViewHandler().getMaxQuantity(stack));
        }

        return instanceQuantity;
    }

    @Override
    public int dragIntoSlot(AbstractContainerMenu container, int channel, Slot slot, int quantity, boolean simulate) {
        if (!simulate) {
            // We temporarily set the activeSlotQuantity to a fixed value, and reset the old value afterwards.
            updateActiveSlot();
            int oldActiveSlotId = this.activeSlotId;
            int activeSlotQuantityOld = this.activeSlotQuantity;

            this.activeSlotQuantity = quantity;
            this.handleClick(container, channel, getActiveSlotId(), 0, false, false, slot.index, false);

            this.activeSlotId = oldActiveSlotId;
            this.activeSlotQuantity = activeSlotQuantityOld;
        }

        IIngredientComponentTerminalStorageHandler<T, M> viewHandler = getViewHandler();
        ItemStack stack = slot.getItem();
        T stackInstance = viewHandler.getInstance(stack);
        IIngredientMatcher<T, M> matcher = ingredientComponent.getMatcher();
        int instanceQuantity = Helpers.castSafe(matcher.getQuantity(stackInstance));
        int maxQuantity = Helpers.castSafe(viewHandler.getMaxQuantity(stack));
        int freeQuantity = maxQuantity - instanceQuantity;
        return Math.min(Math.max(0, quantity), freeQuantity);
    }

    public void resetScale() {
        // Re-init screen to enforce new scale
        container.screen.init();
    }

    public int getLastChangeId() {
        return lastChangeId;
    }

    public static class InstanceWithMetadata<T> {

        private final T instance;
        @Nullable
        private final HandlerWrappedTerminalCraftingOption<T> craftingOption;

        public InstanceWithMetadata(T instance, @Nullable HandlerWrappedTerminalCraftingOption<T> craftingOption) {
            this.instance = instance;
            this.craftingOption = craftingOption;
        }

        public T getInstance() {
            return instance;
        }

        @Nullable
        public HandlerWrappedTerminalCraftingOption<T> getCraftingOption() {
            return craftingOption;
        }

        public static <T> Comparator<InstanceWithMetadata<T>> createComparator(Comparator<T> comparator) {
            return (o1, o2) -> {
                int comp = comparator.compare(o1.getInstance(), o2.getInstance());
                if (comp == 0) {
                    HandlerWrappedTerminalCraftingOption<T> c1 = o1.getCraftingOption();
                    HandlerWrappedTerminalCraftingOption<T> c2 = o2.getCraftingOption();
                    if (c1 == null) {
                        if (c2 == null) {
                            return 0;
                        } else {
                            return -1;
                        }
                    } else {
                        if (c2 == null) {
                            return 1;
                        } else {
                            return c1.getCraftingOption().compareTo(c2.getCraftingOption());
                        }
                    }
                }
                return comp;
            };
        }

    }

    /**
     * Crafting option outputs that have been filtered and sorted.
     * @param settings The settings that were used for filtering and sorting,
     *                 as determined by {@link #getIngredientsViewSettings(int)}.
     * @param ingredients The filtered and sorted crafting option outputs.
     * @param <T> The instance type.
     */
    protected record FilteredCraftingOptionIngredients<T>(List<Object> settings,
                                                          List<InstanceWithMetadata<T>> ingredients) {}

}
