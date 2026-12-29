package ru.drillmods;

import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraftforge.registries.ForgeRegistries;

/** Бур + модуль = установить. Бур один в сетке = снять последний модуль. */
public class ModuleRecipe extends CustomRecipe {
    public ModuleRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    private record Parts(ItemStack drill, int drillSlot, ItemStack module) {}

    private static Parts parse(CraftingContainer grid) {
        ItemStack drill = ItemStack.EMPTY;
        ItemStack module = ItemStack.EMPTY;
        int drillSlot = -1;
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack s = grid.getItem(i);
            if (s.isEmpty()) continue;
            if (Drill.is(s) && drill.isEmpty()) {
                drill = s;
                drillSlot = i;
            } else if (isModule(s.getItem()) && module.isEmpty()) {
                module = s;
            } else {
                return null;
            }
        }
        return drill.isEmpty() ? null : new Parts(drill, drillSlot, module);
    }

    private static boolean isModule(Item item) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
        return key != null && key.getNamespace().equals(DrillMods.ID);
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        Parts p = parse(grid);
        if (p == null) return false;
        if (p.module.isEmpty()) return !Drill.modules(p.drill).isEmpty();
        if (p.module.is(DrillMods.SLOT.get())) return Drill.extraSlots(p.drill) < 2;
        String id = ForgeRegistries.ITEMS.getKey(p.module.getItem()).getPath();
        if (id.startsWith("fortune") && (Drill.has(p.drill, "fortune3") || Drill.has(p.drill, "fortune5"))) return false;
        return !Drill.has(p.drill, id) && Drill.modules(p.drill).size() < Drill.slots(p.drill);
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        Parts p = parse(grid);
        if (p == null) return ItemStack.EMPTY;
        ListTag list = Drill.modules(p.drill);
        if (p.module.isEmpty()) {
            if (list.isEmpty()) return ItemStack.EMPTY;
            Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(DrillMods.ID, list.getString(list.size() - 1)));
            return new ItemStack(item);
        }
        ItemStack result = p.drill.copy();
        result.setCount(1);
        int extra = Drill.extraSlots(result);
        if (p.module.is(DrillMods.SLOT.get())) extra++;
        else list.add(StringTag.valueOf(ForgeRegistries.ITEMS.getKey(p.module.getItem()).getPath()));
        Drill.save(result, list, extra);
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid) {
        NonNullList<ItemStack> rest = super.getRemainingItems(grid);
        Parts p = parse(grid);
        if (p != null && p.module.isEmpty()) {
            ItemStack drill = p.drill.copy();
            ListTag list = Drill.modules(drill);
            if (!list.isEmpty()) list.remove(list.size() - 1);
            Drill.save(drill, list, Drill.extraSlots(drill));
            rest.set(p.drillSlot, drill);
        }
        return rest;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return DrillMods.MODULE_RECIPE.get();
    }
}
