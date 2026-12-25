package org.domi.furnace.compat.shimgen.o3;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CommandBlockEntity;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsBeehive;
import org.domi.furnace.compat.nms.NmsBlockItems;
import org.domi.furnace.compat.nms.NmsCommandBlocks;
import org.domi.furnace.compat.nms.NmsFurnaceData;
import org.domi.furnace.compat.nms.NmsLinkedGossipContainer;
import org.domi.furnace.compat.nms.NmsLinkedItemCooldowns;
import org.domi.furnace.compat.nms.NmsLinkedPortalProcessor;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** {@link OwnedViewsShellTest} 의 shim 쪽: 주인마다 하나인 보기가 늘 같은 객체이고, 주인과 함께 거둬지는가. */
public final class OwnedViewsProbe {

    private OwnedViewsProbe() {}

    static FurnaceTestServer server;
    static BlockPos at;

    static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    static void same(List<String> out, String what, Supplier<Object> view) {
        Object a = view.get();
        if (a == null) out.add(what + ": no view");
        else if (a != view.get()) out.add(what + ": another object at the second read");
    }

    /** 블록을 놓고 보기를 꺼낸 뒤 치운다. */
    static WeakReference<Object> block(List<String> out, ServerLevel level, Material m, java.util.function.Function<BlockEntity, Object> view) {
        return on(() -> {
            var b = level.getWorld().getBlockAt(at.x(), at.y() + 5, at.z());
            b.setType(m);
            BlockEntity be = level.getBlockEntity(new net.minecraft.core.BlockPos(at.x(), at.y() + 5, at.z()));
            if (be == null) {
                out.add(m + ": no block entity");
                return new WeakReference<>(null);
            }
            same(out, m.toString(), () -> view.apply(be));
            b.setType(Material.AIR);
            return new WeakReference<>(be);
        });
    }

    static WeakReference<Object> entity(List<String> out, ServerLevel level, Portal portal) {
        return on(() -> {
            Villager v = (Villager) EntityType.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            v.moveTo(at.x() + 0.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
            same(out, "gossips outside the world", () -> gossips(v));   // 월드에 들어가며 해시가 바뀐다
            level.addFreshEntity(v, SpawnReason.CUSTOM);
            same(out, "gossips", () -> gossips(v));
            NmsLinkedPortalProcessor.write(v, new net.minecraft.world.entity.PortalProcessor(portal, v.blockPosition()));
            same(out, "portalProcess", () -> NmsLinkedPortalProcessor.read(v));
            same(out, "serverEntity", () -> level.getChunkSource().chunkMap.furnaceTracked(v).serverEntity);
            v.getBukkitEntity().remove();
            return new WeakReference<>(v);
        });
    }

    static Object gossips(Entity v) { return NmsLinkedGossipContainer.of((Villager) v); }

    static ServerPlayer handle(org.domi.furnace.test.TestPlayer tp) { return ((CraftPlayer) Compat.player(tp.player())).getHandle(); }

    static WeakReference<Object> quit(List<String> out, String name) {
        var tp = server.join(name);
        server.tick(3);
        ServerPlayer sp = handle(tp);
        same(out, "cooldowns", () -> NmsLinkedItemCooldowns.of(sp));
        Object old = NmsLinkedItemCooldowns.of(sp);
        tp.close();
        server.tick(5);
        var again = server.join(name);
        server.tick(3);
        if (NmsLinkedItemCooldowns.of(handle(again)) == old) out.add("cooldowns: the view of the closed connection came back after the player joined again");
        again.close();
        server.tick(5);
        return new WeakReference<>(sp);
    }

    public static List<String> run() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("ViewsProbe");
            server.tick(3);
            var loc = tp.player().location();
            at = new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            ServerLevel level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();

            List<String> names = new ArrayList<>();
            List<WeakReference<Object>> refs = new ArrayList<>();
            names.add("chest"); refs.add(block(out, level, Material.CHEST, NmsBlockItems::items));
            names.add("furnace"); refs.add(block(out, level, Material.FURNACE, NmsFurnaceData::dataAccess));
            names.add("beehive"); refs.add(block(out, level, Material.BEEHIVE, NmsBeehive::stored));
            names.add("command block"); refs.add(block(out, level, Material.COMMAND_BLOCK, be -> NmsCommandBlocks.block((CommandBlockEntity) be)));
            names.add("villager"); refs.add(entity(out, level, (Portal) net.minecraft.world.level.block.Blocks.NETHER_PORTAL));
            names.add("player"); refs.add(quit(out, "ViewsQuit"));
            for (int i = 0; i < 4; i++) block(out, level, Material.CHEST, NmsBlockItems::items);   // 서버·청크 거울이 마지막 것을 잠깐 들고 있을 수 있다
            for (int i = 0; i < 100 && refs.stream().anyMatch(r -> r.get() != null); i++) {
                server.tick(1);
                System.gc();
                Thread.sleep(30);
            }
            for (int i = 0; i < refs.size(); i++) if (refs.get(i).get() != null) out.add(names.get(i) + ": still held after it is gone");
        } catch (Throwable t) {
            out.add("probe failed: " + t);
            for (var s : t.getStackTrace()) {
                out.add("  at " + s);
                if (out.size() > 40) break;
            }
        } finally {
            server.close();
        }
        return out;
    }
}
