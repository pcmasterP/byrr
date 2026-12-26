package ru.drillmods;

import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Модули хранятся списком строк в NBT бура. */
final class Drill {
    private static final ResourceLocation DRILL = new ResourceLocation("create_sa", "portable_drill");
    private static final String KEY = "DrillMods";
    private static final String SLOTS = "DrillSlots";

    static boolean is(ItemStack stack) {
        return !stack.isEmpty() && DRILL.equals(ForgeRegistries.ITEMS.getKey(stack.getItem()));
    }

    static ListTag modules(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getList(KEY, Tag.TAG_STRING).copy() : new ListTag();
    }

    static boolean has(ItemStack stack, String id) {
        return modules(stack).contains(StringTag.valueOf(id));
    }

    static int extraSlots(ItemStack stack) {
        return stack.hasTag() ? stack.getTag().getInt(SLOTS) : 0;
    }

    static int slots(ItemStack stack) {
        return 3 + extraSlots(stack);
    }

    static void save(ItemStack stack, ListTag list, int extra) {
        stack.getOrCreateTag().put(KEY, list);
        stack.getOrCreateTag().putInt(SLOTS, extra);
    }
}
