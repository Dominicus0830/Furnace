package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Beehive;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 벌집 담긴 벌 보기(2026-12-20) — 전체 껍데기 쪽. {@link BeehiveShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * NMS BeehiveBlockEntity 의 Paper 몸통(storeBee·getBees·isFull·저장·읽기)이 서버 벌 목록·꽃 위치·최대 벌 수로 돌고, 목록 원소 BeeData 의
 * 칸(틱·나가기 칸)이 서버 벌로 가는지 본다.
 */
public final class ShimBeehiveProbe {
    private ShimBeehiveProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 얇은 껍데기로 컴파일하므로 Paper 몸통 메서드는 이름·인자 수로 찾아 부른다(정적이면 self 는 클래스). */
    static Object call(Object self, String name, Object... args) throws Exception {
        boolean isStatic = self instanceof Class<?>;
        for (Class<?> c = isStatic ? (Class<?>) self : self.getClass(); c != null; c = c.getSuperclass()) {
            for (java.lang.reflect.Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isSynthetic() || m.isBridge()) continue;
                m.setAccessible(true);
                try {
                    return m.invoke(isStatic ? null : self, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause() instanceof Exception x ? x : new RuntimeException(e.getCause());
                }
            }
        }
        throw new NoSuchMethodException(self + "#" + name + "/" + args.length);
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            World w = Bukkit.getWorlds().get(0);
            server.loadChunk(0, 0);
            server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
                try {
                    inRegion(out, w);
                } catch (Exception e) {
                    out.add("threw " + e);
                }
                return null;
            });
            server.tick(1);
        } finally {
            server.close();
        }
        return out;
    }

    /** 월드 밖 벌집(FAWE //regen 의 임시 월드가 나무의 벌집을 만드는 길). */
    @SuppressWarnings("unchecked")
    static void detached(List<String> out, ServerLevel level) throws Exception {
        BlockPos pos = new BlockPos(3, 121, 3);
        Object be = new net.minecraft.world.level.block.entity.BeehiveBlockEntity(pos, net.minecraft.world.level.block.Blocks.BEE_NEST.defaultBlockState());
        net.minecraft.nbt.CompoundTag beeTag = new net.minecraft.nbt.CompoundTag();
        call(be, "storeBee", new net.minecraft.world.level.block.entity.BeehiveBlockEntity.Occupant(net.minecraft.world.item.component.TypedEntityData.of(net.minecraft.world.entity.EntityType.BEE, beeTag), 100, 600));
        call(be, "storeBee", new net.minecraft.world.level.block.entity.BeehiveBlockEntity.Occupant(net.minecraft.world.item.component.TypedEntityData.of(net.minecraft.world.entity.EntityType.BEE, beeTag), 200, 2400));
        check(out, "detached count", 2, call(be, "getOccupantCount"));
        net.minecraft.nbt.CompoundTag saved = (net.minecraft.nbt.CompoundTag) call(be, "saveWithoutMetadata", level.registryAccess());
        check(out, "detached saved bees", 2, saved.getListOrEmpty("bees").size());
        check(out, "detached saved ticks", 200, saved.getListOrEmpty("bees").getCompoundOrEmpty(1).getIntOr("ticks_in_hive", 0));
        check(out, "detached saved occupation", 2400, saved.getListOrEmpty("bees").getCompoundOrEmpty(1).getIntOr("min_ticks_in_hive", 0));

        Class<?> nms = Class.forName("org.domi.furnace.compat.nms.NmsBeehive");
        List<Object> stored = (List<Object>) call(nms, "stored", be);
        check(out, "detached same bee object", true, stored.get(0) == stored.get(0));
        check(out, "detached no flower", false, call(be, "hasSavedFlowerPos"));
        call(nms, "savedFlowerPos", be, new BlockPos(5, 64, 6));
        check(out, "detached flower", new BlockPos(5, 64, 6), call(nms, "savedFlowerPos", be));
        stored.remove(0);
        check(out, "detached removed", 1, call(be, "getOccupantCount"));
        check(out, "detached kept", 200, ((net.minecraft.nbt.CompoundTag) call(be, "saveWithoutMetadata", level.registryAccess())).getListOrEmpty("bees").getCompoundOrEmpty(0).getIntOr("ticks_in_hive", 0));
        call(be, "loadWithComponents", saved, level.registryAccess());
        check(out, "detached loaded", 2, call(be, "getOccupantCount"));
        check(out, "detached loaded saves", 2, ((net.minecraft.nbt.CompoundTag) call(be, "saveWithoutMetadata", level.registryAccess())).getListOrEmpty("bees").size());
    }

    /** 그 칸의 region 스레드에서. */
    @SuppressWarnings("unchecked")
    static void inRegion(List<String> out, World w) throws Exception {
        org.bukkit.block.Block b = w.getBlockAt(3, 120, 3);
        b.setType(Material.BEEHIVE);
        ServerLevel level = ((CraftWorld) w).getHandle();
        detached(out, level);
        BlockPos pos = new BlockPos(3, 120, 3);
        Object be = level.getBlockEntity(pos);
        check(out, "empty", true, call(be, "isEmpty"));

        // Paper storeBee: new BeeData 를 목록에 넣는다 — 서버 벌집에 벌이 생긴다
        Class<?> occ = Class.forName("net.minecraft.world.level.block.entity.BeehiveBlockEntity$Occupant");
        call(be, "storeBee", call(occ, "create", 100));
        check(out, "occupant count", 1, call(be, "getOccupantCount"));
        check(out, "bukkit entity count", 1, ((Beehive) b.getState()).getEntityCount());

        Class<?> nms = Class.forName("org.domi.furnace.compat.nms.NmsBeehive");
        List<Object> stored = (List<Object>) call(nms, "stored", be);
        check(out, "same list view", true, stored == call(nms, "stored", be));
        Object bee = stored.get(0);
        check(out, "same bee object", true, bee == stored.get(0));
        check(out, "ticks in hive", 100, call(call(bee, "toOccupant"), "ticksInHive"));
        check(out, "no nectar", false, call(bee, "hasNectar"));
        // BeeData.tick 은 서버 벌의 칸을 센다(나가기 칸은 Paper 처럼 ticksInHive 에서 시작)
        call(bee, "tick");
        check(out, "ticked", 101, call(call(bee, "toOccupant"), "ticksInHive"));
        List<Object> bees = (List<Object>) call(be, "getBees");
        check(out, "getBees ticks", 101, call(bees.get(0), "ticksInHive"));

        // 최대 벌 수: Bukkit 이 바꾼 서버 값으로 isFull
        check(out, "not full", false, call(be, "isFull"));
        Beehive state = (Beehive) b.getState();
        state.setMaxEntities(1);
        state.update(true);
        check(out, "full at one", true, call(be, "isFull"));

        // 꽃 위치: 서버 값
        check(out, "no flower", false, call(be, "hasSavedFlowerPos"));
        call(nms, "savedFlowerPos", be, new BlockPos(5, 64, 6));
        check(out, "has flower", true, call(be, "hasSavedFlowerPos"));
        check(out, "bukkit flower", new org.bukkit.Location(w, 5, 64, 6), ((Beehive) b.getState()).getFlower());

        // 저장: Paper saveAdditional 이 서버 벌·최대 수를 쓴다
        net.minecraft.nbt.CompoundTag saved = (net.minecraft.nbt.CompoundTag) call(be, "saveWithoutMetadata", level.registryAccess());
        check(out, "saved bees", 1, saved.getListOrEmpty("bees").size());
        check(out, "saved max", 1, saved.getInt("Bukkit.MaxEntities"));

        // 목록 지우기, stored = 새 목록 대입(Paper loadAdditional 의 첫 줄 — 그 몸통은 BlockEntity.loadAdditional 뿌리로 아직 던진다)
        Object kept = stored.get(0);
        stored.remove(0);
        check(out, "removed", 0, ((Beehive) b.getState()).getEntityCount());
        call(nms, "stored", be, new ArrayList<>(List.of(kept)));
        check(out, "assigned back", 1, ((Beehive) b.getState()).getEntityCount());
        check(out, "kept bee object", true, stored.get(0) == kept);
        check(out, "kept ticks", 101, call(call(kept, "toOccupant"), "ticksInHive"));
        call(nms, "stored", be, new ArrayList<>());
        check(out, "assigned empty", 0, call(be, "getOccupantCount"));
    }
}
