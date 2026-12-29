package ru.drillmods;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(DrillMods.ID)
public class DrillMods {
    public static final String ID = "drillmods";

    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<RecipeSerializer<?>> RECIPES = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    static final RegistryObject<Item> MAGNET = module("magnet");
    static final RegistryObject<Item> TANK = module("tank");
    static final RegistryObject<Item> WIDE = module("wide");
    static final RegistryObject<Item> SLOT = module("slot");
    static final RegistryObject<Item> SMELT = module("smelt");
    static final RegistryObject<Item> FORTUNE3 = module("fortune3");
    static final RegistryObject<Item> FORTUNE5 = module("fortune5");

    static final RegistryObject<RecipeSerializer<ModuleRecipe>> MODULE_RECIPE =
        RECIPES.register("module", () -> new SimpleCraftingRecipeSerializer<>(ModuleRecipe::new));

    static {
        TABS.register("tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.drillmods"))
            .icon(() -> new ItemStack(MAGNET.get()))
            .displayItems((p, out) -> {
                out.accept(MAGNET.get());
                out.accept(TANK.get());
                out.accept(WIDE.get());
                out.accept(SMELT.get());
                out.accept(FORTUNE3.get());
                out.accept(FORTUNE5.get());
                out.accept(SLOT.get());
            })
            .build());
    }

    private static RegistryObject<Item> module(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().stacksTo(16)));
    }

    public DrillMods() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        RECIPES.register(bus);
        TABS.register(bus);
    }
}
