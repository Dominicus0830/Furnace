package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.RecipeBook;
import net.minecraft.stats.StatsCounter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/**
 * 서버에 주인이 없는 객체({@code new StatsCounter()}·{@code new RecipeBook()}·{@code new GoalSelector()}), 인벤토리 변경 수,
 * {@code ServerPlayerGameMode#useItemOn} — 전체 껍데기 쪽. {@link OwnerlessShellTest} 가 부른다.
 */
public final class ShimOwnerlessProbe {
    private ShimOwnerlessProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!java.util.Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 전체 껍데기에만 있는 Paper 몸통은 이름·인자 수로 부른다(시험은 잠금 껍데기로 컴파일한다). */
    static Object call(Object target, String name, Object... args) throws Exception {
        Class<?> type = target instanceof Class<?> c ? c : target.getClass();
        for (var m : type.getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isBridge()) continue;
            boolean fits = true;
            for (int i = 0; i < args.length; i++) fits &= m.getParameterTypes()[i].isPrimitive() || m.getParameterTypes()[i].isInstance(args[i]);
            if (fits) return m.invoke(target instanceof Class<?> ? null : target, args);
        }
        throw new NoSuchMethodException(type.getName() + "#" + name);
    }

    /** 시작·틱·멈춤을 적는 목표. */
    static final class Recorder extends Goal {
        final List<String> log = new ArrayList<>();
        final String name;
        boolean usable = true;

        Recorder(String name) {
            this.name = name;
            setFlags(java.util.EnumSet.of(Goal.Flag.MOVE));
        }

        @Override public boolean canUse() { return usable; }
        @Override public void start() { log.add("start " + name); }
        @Override public void stop() { log.add("stop " + name); }
        @Override public void tick() { log.add("tick " + name); }
    }

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer t = server.join("Ownerless");
            server.tick(3);
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            ServerPlayer sp = p.getHandle();

            Class<?> stats = Class.forName("net.minecraft.stats.Stats");
            Object custom = stats.getField("CUSTOM").get(null);
            Object stat = call(custom, "get", stats.getField("JUMP").get(null));
            StatsCounter counter = new StatsCounter();
            check(out, "new counter", 0, call(counter, "getValue", stat));
            call(counter, "setValue", sp, stat, 7);
            check(out, "set counter", 7, call(counter, "getValue", stat));
            check(out, "server stat untouched", 0, p.getStatistic(org.bukkit.Statistic.JUMP));

            var recipeKey = net.minecraft.resources.ResourceKey.<net.minecraft.world.item.crafting.Recipe<?>>create(net.minecraft.core.registries.Registries.RECIPE, net.minecraft.resources.ResourceLocation.parse("minecraft:stick"));
            RecipeBook book = new net.minecraft.stats.ServerRecipeBook((key, consumer) -> { });
            var id = recipeKey;
            var crafting = net.minecraft.world.inventory.RecipeBookType.CRAFTING;
            check(out, "new book", false, call(book, "contains", id));
            check(out, "new book open", false, call(book, "isOpen", crafting));
            call(book, "setOpen", crafting, true);
            check(out, "book open", true, call(book, "isOpen", crafting));
            @SuppressWarnings("unchecked")
            var known = (java.util.Set<Object>) FieldRedirects.get$ServerRecipeBook$known((net.minecraft.stats.ServerRecipeBook) book);
            known.add(id);
            check(out, "book contains", true, call(book, "contains", id));

            GoalSelector selector = new GoalSelector();
            Recorder low = new Recorder("low"), high = new Recorder("high");
            selector.addGoal(5, low);
            selector.tick();
            check(out, "goal starts", List.of("start low", "tick low"), low.log);
            selector.addGoal(1, high);
            selector.tick();
            check(out, "lower priority replaced", List.of("start low", "tick low", "stop low"), low.log);
            check(out, "higher priority runs", List.of("start high", "tick high"), high.log);
            check(out, "has tasks", true, selector.hasTasks());
            selector.removeGoal(high);
            check(out, "removed goal stops", "stop high", high.log.get(high.log.size() - 1));
            check(out, "goals left", 1, selector.getAvailableGoals().size());

            Inventory own = new Inventory(sp, new net.minecraft.world.entity.EntityEquipment());
            int before = own.getTimesChanged();
            own.setChanged();
            check(out, "own inventory count", before + 1, own.getTimesChanged());
            Inventory live = sp.getInventory();
            int seen = live.getTimesChanged();
            p.getInventory().setItem(0, new org.bukkit.inventory.ItemStack(Material.STONE, 3));
            server.tick(2);
            check(out, "live inventory count grows", true, live.getTimesChanged() > seen);

            // 블록 우클릭: 손의 돌을 바닥 칸 위에 놓는다
            var floor = p.getLocation().add(2, 0, 0);
            var spot = new org.domi.furnace.api.world.BlockPos(floor.getBlockX(), floor.getBlockY(), floor.getBlockZ());
            server.onRegion(spot, () -> {
                floor.getBlock().setType(Material.DIRT);
                floor.getBlock().getRelative(0, 1, 0).setType(Material.AIR);
                return null;
            });
            p.getInventory().setHeldItemSlot(0);
            server.tick(2);
            BlockPos at = new BlockPos(spot.x(), spot.y(), spot.z());
            var hit = new BlockHitResult(new Vec3(spot.x() + 0.5, spot.y() + 1.0, spot.z() + 0.5), Direction.UP, at, false);
            InteractionResult r = server.onRegion(spot, () -> sp.gameMode.useItemOn(sp, sp.level(), sp.getItemInHand(InteractionHand.MAIN_HAND),
                    InteractionHand.MAIN_HAND, hit));
            server.tick(2);
            check(out, "use result consumes", true, r.consumesAction());
            check(out, "block placed", Material.STONE, server.onRegion(spot, () -> floor.getBlock().getRelative(0, 1, 0).getType()));
            check(out, "hand count", 2, p.getInventory().getItem(0).getAmount());
        } finally {
            server.close();
        }
        return out;
    }
}
