package org.cyclops.integratedterminals.proxy;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.cyclops.cyclopscore.client.key.IKeyRegistry;
import org.cyclops.cyclopscore.init.ModBase;
import org.cyclops.cyclopscore.inventory.ItemLocation;
import org.cyclops.cyclopscore.inventory.PlayerExtendedInventoryIterator;
import org.cyclops.cyclopscore.proxy.ClientProxyComponent;
import org.cyclops.integratedterminals.IntegratedTerminals;
import org.cyclops.integratedterminals.Reference;
import org.cyclops.integratedterminals.client.gui.tooltip.ClientCraftingOptionIngredientsTooltip;
import org.cyclops.integratedterminals.client.gui.tooltip.ClientCraftingOptionMachinesTooltip;
import org.cyclops.integratedterminals.client.gui.tooltip.CraftingOptionIngredientsTooltip;
import org.cyclops.integratedterminals.client.gui.tooltip.CraftingOptionMachinesTooltip;
import org.cyclops.integratedterminals.item.ItemTerminalCraftingJobPortable;
import org.cyclops.integratedterminals.item.ItemTerminalStoragePortable;
import org.cyclops.integratedterminals.network.packet.OpenCraftingJobsItemGuiPacket;
import org.cyclops.integratedterminals.network.packet.TerminalStorageIngredientItemOpenGenericPacket;
import org.lwjgl.glfw.GLFW;

import java.util.function.Consumer;

/**
 * Proxy for the client side.
 *
 * @author rubensworks
 *
 */
public class ClientProxy extends ClientProxyComponent {

    private static final String KEYBINDING_CATEGORY_NAME = "key.categories." + Reference.MOD_ID;

    public static final KeyMapping TERMINAL_TAB_NEXT = new KeyMapping(
            "key." + Reference.MOD_ID + ".terminal.tab.next",
            KeyConflictContext.GUI, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_TAB,
            KEYBINDING_CATEGORY_NAME);
    public static final KeyMapping TERMINAL_TAB_PREVIOUS = new KeyMapping(
            "key." + Reference.MOD_ID + ".terminal.tab.previous",
            KeyConflictContext.GUI, KeyModifier.SHIFT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_TAB,
            KEYBINDING_CATEGORY_NAME);
    public static final KeyMapping TERMINAL_CRAFTINGGRID_CLEARPLAYER = new KeyMapping(
            "key." + Reference.MOD_ID + ".terminal.craftinggrid.clearplayer",
            KeyConflictContext.GUI, KeyModifier.SHIFT, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C,
            KEYBINDING_CATEGORY_NAME);
    public static final KeyMapping TERMINAL_CRAFTINGGRID_CLEARSTORAGE = new KeyMapping(
            "key." + Reference.MOD_ID + ".terminal.craftinggrid.clearstorage",
            KeyConflictContext.GUI, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C,
            KEYBINDING_CATEGORY_NAME);
    public static final KeyMapping TERMINAL_CRAFTINGGRID_BALANCE = new KeyMapping(
            "key." + Reference.MOD_ID + ".terminal.craftinggrid.balance",
            KeyConflictContext.GUI, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B,
            KEYBINDING_CATEGORY_NAME);
    public static final KeyMapping TERMINAL_STORAGE_PORTABLE_OPEN = new KeyMapping(
            "key." + Reference.MOD_ID + ".terminal.portable.open",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C,
            KEYBINDING_CATEGORY_NAME);

    public static final KeyMapping TERMINAL_CRAFTING_JOB_PORTABLE_OPEN = new KeyMapping(
            "key." + Reference.MOD_ID + ".terminal.crafting_job.portable.open",
            KeyConflictContext.IN_GAME, InputConstants.UNKNOWN,
            KEYBINDING_CATEGORY_NAME);

    public ClientProxy() {
        super(new CommonProxy());

        getMod().getModEventBus().addListener(this::registerClientTooltipComponentFactories);
    }

    @Override
    public ModBase getMod() {
        return IntegratedTerminals._instance;
    }

    public void registerClientTooltipComponentFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(CraftingOptionIngredientsTooltip.class, ClientCraftingOptionIngredientsTooltip::new);
        event.register(CraftingOptionMachinesTooltip.class, ClientCraftingOptionMachinesTooltip::new);
    }

    @Override
    public void registerKeyBindings(IKeyRegistry keyRegistry, RegisterKeyMappingsEvent event) {
        event.register(TERMINAL_TAB_NEXT);
        event.register(TERMINAL_TAB_PREVIOUS);
        event.register(TERMINAL_CRAFTINGGRID_CLEARPLAYER);
        event.register(TERMINAL_CRAFTINGGRID_CLEARSTORAGE);
        event.register(TERMINAL_CRAFTINGGRID_BALANCE);
        event.register(TERMINAL_STORAGE_PORTABLE_OPEN);
        event.register(TERMINAL_CRAFTING_JOB_PORTABLE_OPEN);

        keyRegistry.addKeyHandler(TERMINAL_STORAGE_PORTABLE_OPEN,
                (kb) -> sendForFirstItem(ItemTerminalStoragePortable.class, TerminalStorageIngredientItemOpenGenericPacket::send));
        keyRegistry.addKeyHandler(TERMINAL_CRAFTING_JOB_PORTABLE_OPEN,
                (kb) -> sendForFirstItem(ItemTerminalCraftingJobPortable.class, OpenCraftingJobsItemGuiPacket::send));
    }

    /**
     * Send the location of the first item of the given type in the player's inventory, if there is one.
     */
    private static void sendForFirstItem(Class<? extends Item> itemClass, Consumer<ItemLocation> sender) {
        LocalPlayer player = Minecraft.getInstance().player;
        PlayerExtendedInventoryIterator it = new PlayerExtendedInventoryIterator(player);
        while (it.hasNext()) {
            ItemLocation itemLocation = it.nextIndexed();
            if (itemClass.isInstance(itemLocation.getItemStack(player).getItem())) {
                sender.accept(itemLocation);
                return;
            }
        }
    }
}
