package org.cyclops.integratedterminals.client.gui.container.component;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.cyclops.commoncapabilities.api.capability.itemhandler.ItemMatch;
import org.cyclops.commoncapabilities.api.ingredient.IPrototypedIngredient;
import org.cyclops.commoncapabilities.api.ingredient.IngredientComponent;
import org.cyclops.commoncapabilities.api.ingredient.PrototypedIngredient;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.ITerminalCraftingPlanFlat;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.TerminalCraftingJobStatus;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.TerminalCraftingPlanFlatStatic;
import org.cyclops.integratedterminals.api.terminalstorage.crafting.TerminalCraftingPlanStatic;
import sun.misc.Unsafe;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * Checks outside the game, on real item stacks, that the flat crafting plan finds the same ingredient again
 * in the plan that was shown before: whatever its quantity, and not when its data differs.
 */
public class PlanChangesRig {

    static IngredientComponent<ItemStack, Integer> ITEMS;

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void main(String[] args) throws Exception {
        // The game's mod list, which item code asks for, does not exist outside the game
        Field uf = Unsafe.class.getDeclaredField("theUnsafe");
        uf.setAccessible(true);
        Unsafe u = (Unsafe) uf.get(null);
        Class<?> modListClass = Class.forName("net.neoforged.fml.loading.LoadingModList");
        Object modList = u.allocateInstance(modListClass);
        for (Field f : modListClass.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) {
                if (f.getType() == modListClass) u.putObject(u.staticFieldBase(f), u.staticFieldOffset(f), modList);
            } else if (f.getType() == List.class) {
                u.putObject(modList, u.objectFieldOffset(f), new ArrayList<>());
            } else if (f.getType() == Map.class) {
                u.putObject(modList, u.objectFieldOffset(f), new HashMap<>());
            }
        }
        net.minecraft.SharedConstants.tryDetectVersion();
        try {
            net.minecraft.server.Bootstrap.bootStrap();
        } catch (Throwable t) {
            // Outside the game the language file is missing, which fails a late self-check; the registries are ready by then.
        }
        // In the game, Common Capabilities and Cyclops Core set these up when they load
        net.minecraft.core.MappedRegistry<IngredientComponent<?, ?>> registry = new net.minecraft.core.MappedRegistry<>(
                net.minecraft.resources.ResourceKey.createRegistryKey(ResourceLocation.parse("commoncapabilities:ingredientcomponents")),
                com.mojang.serialization.Lifecycle.stable());
        IngredientComponent.REGISTRY = registry;
        IngredientComponent.ITEMSTACK = org.cyclops.commoncapabilities.IngredientComponents.ITEMSTACK;
        Registry.register(registry, ResourceLocation.parse("minecraft:itemstack"), IngredientComponent.ITEMSTACK);
        ItemMatch.DATA_COMPARATOR = new org.cyclops.commoncapabilities.ingredient.DataComparator(new HashSet<>());
        org.cyclops.cyclopscore.helper.IBaseHelpers baseHelpers = new org.cyclops.cyclopscore.helper.BaseHelpersCommon();
        org.cyclops.cyclopscore.helper.IItemStackHelpers itemStackHelpers = new org.cyclops.cyclopscore.helper.ItemStackHelpersNeoForge();
        Object modHelpers = java.lang.reflect.Proxy.newProxyInstance(PlanChangesRig.class.getClassLoader(),
                new Class<?>[]{org.cyclops.cyclopscore.helper.IModHelpers.class}, (proxy, method, a) -> {
                    if (method.getName().equals("getBaseHelpers")) return baseHelpers;
                    if (method.getName().equals("getItemStackHelpers")) return itemStackHelpers;
                    throw new UnsupportedOperationException(method.getName());
                });
        org.cyclops.cyclopscore.helper.CyclopsCoreInstance.MOD = (org.cyclops.cyclopscore.init.IModBase) java.lang.reflect.Proxy.newProxyInstance(
                PlanChangesRig.class.getClassLoader(), new Class<?>[]{org.cyclops.cyclopscore.init.IModBase.class}, (proxy, method, a) -> {
                    if (method.getName().equals("getModHelpers")) return modHelpers;
                    throw new UnsupportedOperationException(method.getName());
                });
        ITEMS = IngredientComponent.ITEMSTACK;

        ItemStack wornPickaxe = new ItemStack(Items.IRON_PICKAXE);
        wornPickaxe.setDamageValue(10);

        // The plan for 1: 4 ingots from storage, 2 sticks to craft, a new pickaxe from storage
        ITerminalCraftingPlanFlat<Integer> before = plan(
                entry(new ItemStack(Items.IRON_INGOT, 4), 0, 4, 0),
                entry(new ItemStack(Items.STICK, 2), 2, 0, 0),
                entry(new ItemStack(Items.IRON_PICKAXE), 0, 1, 0));
        // The plan for 3: 12 ingots of which 2 are missing, 6 sticks, a worn pickaxe, and planks that were not needed before
        ITerminalCraftingPlanFlat<Integer> after = plan(
                entry(new ItemStack(Items.IRON_INGOT, 12), 0, 10, 2),
                entry(new ItemStack(Items.STICK, 6), 6, 0, 0),
                entry(wornPickaxe, 0, 1, 0),
                entry(new ItemStack(Items.OAK_PLANKS, 3), 0, 3, 0));

        String[] names = {"iron ingot", "stick", "worn pickaxe", "oak planks"};
        long[][] expected = {{8, 2, 1}, {4, 0, 0}, {1, 0, 0}, {3, 0, 0}};
        List<GuiCraftingPlanFlat.Element> elements = GuiCraftingPlanFlat.getElements(after, before);
        boolean ok = elements.size() == 4;
        for (int i = 0; i < elements.size(); i++) {
            GuiCraftingPlanFlat.Element e = elements.get(i);
            long[] got = {e.getQuantityChange(), e.getMissingQuantityChange(), e.isNewlyMissing() ? 1 : 0};
            boolean same = java.util.Arrays.equals(got, expected[i]);
            ok &= same;
            System.out.println(String.format("%-13s needed %+d, missing %+d, newly missing %s   %s", names[i], got[0], got[1], got[2] == 1, same ? "as expected" : "WRONG, expected " + java.util.Arrays.toString(expected[i])));
        }
        List<GuiCraftingPlanFlat.Element> plain = GuiCraftingPlanFlat.getElements(after);
        boolean unmarked = plain.stream().allMatch(e -> e.getQuantityChange() == 0 && e.getMissingQuantityChange() == 0 && !e.isNewlyMissing());
        System.out.println("without a previous plan nothing is marked: " + unmarked);
        System.out.println(ok && unmarked ? "RIG OK" : "RIG FAILED");
    }

    static TerminalCraftingPlanFlatStatic.Entry entry(ItemStack stack, long toCraft, long inStorage, long missing) {
        List<IPrototypedIngredient<?, ?>> instances = new ArrayList<>();
        instances.add(new PrototypedIngredient<>(ITEMS, stack, ItemMatch.ITEM | ItemMatch.DATA));
        return new TerminalCraftingPlanFlatStatic.Entry(instances, toCraft, 0, inStorage, missing);
    }

    static ITerminalCraftingPlanFlat<Integer> plan(TerminalCraftingPlanFlatStatic.Entry... entries) {
        return new TerminalCraftingPlanFlatStatic<>(0, new ArrayList<>(List.of(entries)), new ArrayList<>(),
                TerminalCraftingJobStatus.UNSTARTED, TerminalCraftingPlanStatic.Label.VALID, -1, 0, null);
    }
}
