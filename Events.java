package ru.drillmods;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.Tags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

@Mod.EventBusSubscriber(modid = DrillMods.ID)
public class Events {
    private record Job(ServerPlayer player, ServerLevel level, BlockPos pos, Direction face,
                       ItemStack drill, FluidStack first, FluidStack second) {}

    private static final List<Job> JOBS = new ArrayList<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) return;
        ItemStack drill = player.getMainHandItem();
        if (!Drill.is(drill) || Drill.modules(drill).isEmpty()) return;
        IFluidHandler tanks = drill.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
        if (tanks == null) return;
        FluidStack first = tanks.getFluidInTank(0).copy();
        FluidStack second = tanks.getFluidInTank(1).copy();
        if (first.isEmpty() || second.isEmpty()) return;
        Direction face = player.pick(6.0, 0.0f, false) instanceof BlockHitResult hit ? hit.getDirection() : Direction.UP;
        JOBS.add(new Job(player, level, event.getPos().immutable(), face, drill, first, second));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || JOBS.isEmpty()) return;
        for (Job job : JOBS) {
            if (Drill.has(job.drill, "wide") && !job.player.isShiftKeyDown()) wide(job);
            if (Drill.has(job.drill, "smelt")) smelt(job);
            if (Drill.has(job.drill, "tank")) refund(job);
            if (Drill.has(job.drill, "magnet")) magnet(job);
        }
        JOBS.clear();
    }

    private static void wide(Job job) {
        IFluidHandler tanks = job.drill.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
        if (tanks == null) return;
        for (int a = -2; a <= 2; a++) {
            for (int b = -2; b <= 2; b++) {
                if (tanks.getFluidInTank(0).isEmpty() || tanks.getFluidInTank(1).isEmpty()) return;
                BlockPos pos = switch (job.face.getAxis()) {
                    case X -> job.pos.offset(0, a, b);
                    case Y -> job.pos.offset(a, 0, b);
                    case Z -> job.pos.offset(a, b, 0);
                };
                BlockState state = job.level.getBlockState(pos);
                float hardness = state.getDestroySpeed(job.level, pos);
                boolean diggable = state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(BlockTags.MINEABLE_WITH_SHOVEL);
                if (!diggable || state.hasBlockEntity() || hardness < 0 || hardness >= 50) continue;
                if (!job.level.mayInteract(job.player, pos)) continue;
                Block.dropResources(state, job.level, pos, null, job.player, job.drill);
                job.level.destroyBlock(pos, false);
                for (int t = 0; t < 2; t++) {
                    FluidStack now = tanks.getFluidInTank(t).copy();
                    if (now.isEmpty()) continue;
                    now.setAmount(10);
                    tanks.drain(now, IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }
    }

    // Большой бак возвращает 4/5 топлива и воды: заряда хватает в 5 раз дольше
    private static void refund(Job job) {
        IFluidHandler tanks = job.drill.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
        if (tanks == null) return;
        FluidStack[] before = {job.first, job.second};
        for (int t = 0; t < 2; t++) {
            int used = before[t].getAmount() - tanks.getFluidInTank(t).getAmount();
            if (used <= 0) continue;
            FluidStack back = before[t].copy();
            back.setAmount(used * 4 / 5);
            tanks.fill(back, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    // Плавит только руду и сырьё, по 5 лавы за предмет
    private static void smelt(Job job) {
        IFluidHandler tanks = job.drill.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElse(null);
        if (tanks == null) return;
        AABB area = new AABB(job.pos).inflate(3);
        for (ItemEntity entity : job.level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getAge() < 5)) {
            ItemStack input = entity.getItem();
            if (!input.is(Tags.Items.RAW_MATERIALS) && !input.is(Tags.Items.ORES)) continue;
            var recipe = job.level.getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SimpleContainer(input), job.level);
            if (recipe.isEmpty()) continue;
            FluidStack cost = new FluidStack(Fluids.LAVA, 5 * input.getCount());
            if (tanks.drain(cost, IFluidHandler.FluidAction.SIMULATE).getAmount() < cost.getAmount()) continue;
            tanks.drain(cost, IFluidHandler.FluidAction.EXECUTE);
            ItemStack output = recipe.get().getResultItem(job.level.registryAccess()).copy();
            output.setCount(output.getCount() * input.getCount());
            entity.setItem(output);
        }
    }

    private static void magnet(Job job) {
        AABB area = new AABB(job.pos).inflate(3);
        for (ItemEntity item : job.level.getEntitiesOfClass(ItemEntity.class, area, e -> e.getAge() < 5)) {
            item.setNoPickUpDelay();
            item.setPos(job.player.getX(), job.player.getY(), job.player.getZ());
        }
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (!Drill.is(stack)) return;
        ListTag list = Drill.modules(stack);
        event.getToolTip().add(Component.translatable("drillmods.slots", list.size(), Drill.slots(stack))
            .withStyle(ChatFormatting.GOLD));
        for (int i = 0; i < list.size(); i++) {
            event.getToolTip().add(Component.translatable("item.drillmods." + list.getString(i))
                .withStyle(ChatFormatting.GRAY));
        }
    }
}
