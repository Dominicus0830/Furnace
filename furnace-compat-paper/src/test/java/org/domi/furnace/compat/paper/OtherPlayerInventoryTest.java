package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.ByteBuf;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** 다른 플레이어 인벤토리 창(Paper openInventory(player.getInventory())): 누가 만져도 아이템 총수가 그대로여야 한다(복사·소실 없음). */
class OtherPlayerInventoryTest {

    private static final int DIAMONDS = 64 + 32 + 7;

    private static void click(TestPlayer tp, int containerId, int slot, int button, int mode) {
        tp.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_CONTAINER_CLICK, b -> {
            b.writeByte(containerId);
            writeVarInt(b, 0);
            b.writeShort(slot);
            b.writeByte(button);
            writeVarInt(b, mode);
            writeVarInt(b, 0);
            writeVarInt(b, 0);
        });
    }

    private static void writeVarInt(ByteBuf b, int v) {
        while ((v & ~0x7F) != 0) {
            b.writeByte((v & 0x7F) | 0x80);
            v >>>= 7;
        }
        b.writeByte(v);
    }

    private static final class World implements AutoCloseable {
        final FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start();
        final TestPlayer a, b;
        final Player viewer, target;

        World() {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            a = server.join("Viewer");
            b = server.join("Target");
            server.tick(3);
            server.awaitPlayersTicking();
            viewer = Compat.player(a.player());
            target = Compat.player(b.player());
            on(b, () -> {
                target.getInventory().setItem(0, new ItemStack(Material.DIAMOND, 64));   // 핫바 0 = 창 칸 0
                target.getInventory().setItem(9, new ItemStack(Material.DIAMOND, 32));   // 주 인벤토리 = 창 칸 9
                target.getInventory().setItem(10, new ItemStack(Material.DIAMOND, 7));
            });
        }

        void on(TestPlayer tp, Runnable task) {
            var l = tp.player().location();
            server.onRegion(new BlockPos((int) Math.floor(l.x()), (int) Math.floor(l.y()), (int) Math.floor(l.z())), () -> {
                task.run();
                return null;
            });
        }

        int held(TestPlayer tp, Player p) {
            int[] n = new int[1];
            on(tp, () -> {
                for (ItemStack s : p.getInventory().getContents()) if (s != null && s.getType() == Material.DIAMOND) n[0] += s.getAmount();
                ItemStack cursor = p.getItemOnCursor();
                if (cursor.getType() == Material.DIAMOND) n[0] += cursor.getAmount();
            });
            return n[0];
        }

        int dropped() {
            var world = Compat.world(server.overworld());
            return world.getEntitiesByClass(org.bukkit.entity.Item.class).stream().map(org.bukkit.entity.Item::getItemStack)
                    .filter(s -> s.getType() == Material.DIAMOND).mapToInt(ItemStack::getAmount).sum();
        }

        void settle() {
            server.tick(3);
            a.sync();
            if (b.isConnected()) b.sync();
            server.tick(3);
        }

        void open() {
            on(a, () -> viewer.openInventory(target.getInventory()));
            for (int i = 0; i < 100 && !"minecraft:chest".equals(a.player().openContainerType()); i++) server.tick(1);
            assertEquals("minecraft:chest", a.player().openContainerType());
            settle();
        }

        /** 두 사람이 같은 칸들을 동시에 집고 놓고 빠르게 옮긴다(보는 창 칸 i = 대상 창 칸: 핫바 i→36+i, 주 i→i). */
        void hammer() throws Exception {
            ExecutorService pool = Executors.newFixedThreadPool(2);
            try {
                Future<?> mine = pool.submit(() -> {
                    for (int i = 0; i < 40; i++) {
                        click(a, 1, 0, 0, 0);
                        click(a, 1, 9, i & 1, 0);
                        click(a, 1, 10, 0, 1);
                        click(a, 1, 0, 0, 0);
                        click(a, 1, 36, 0, 1);
                    }
                });
                Future<?> theirs = pool.submit(() -> {
                    for (int i = 0; i < 40; i++) {
                        click(b, 0, 36, 0, 0);
                        click(b, 0, 9, i & 1, 0);
                        click(b, 0, 10, 0, 1);
                        click(b, 0, 36, 0, 0);
                    }
                });
                mine.get(60, TimeUnit.SECONDS);
                theirs.get(60, TimeUnit.SECONDS);
            } finally {
                pool.shutdownNow();
            }
            settle();
        }

        @Override
        public void close() { server.close(); }
    }

    @Test
    void bothClickingAtOnceKeepsTheTotal() throws Exception {
        try (World w = new World()) {
            w.open();
            click(w.a, 1, 0, 0, 0);   // 대상의 핫바 첫 칸 64개를 커서로
            w.settle();
            assertEquals(64, w.held(w.a, w.viewer), "보는 창의 첫 칸이 대상의 핫바 0 이다");
            click(w.a, 1, 0, 0, 0);
            w.hammer();
            assertEquals(DIAMONDS, w.held(w.a, w.viewer) + w.held(w.b, w.target) + w.dropped());
        }
    }

    @Test
    void farApartPlayersKeepTheTotal() throws Exception {
        try (World w = new World()) {
            var l = w.b.player().location();
            w.server.loadChunk(((int) l.x() >> 4) + 60, (int) l.z() >> 4);
            w.on(w.b, () -> w.target.teleport(w.target.getLocation().add(960, 40, 0)));
            w.settle();
            assertTrue(w.b.player().location().x() - l.x() > 900, "대상이 먼 region 으로 갔다");
            w.open();
            click(w.a, 1, 0, 0, 0);
            w.settle();
            assertEquals(64, w.held(w.a, w.viewer), "다른 region 의 대상 인벤토리도 클릭이 된다");
            click(w.a, 1, 0, 0, 0);
            w.hammer();
            assertEquals(DIAMONDS, w.held(w.a, w.viewer) + w.held(w.b, w.target) + w.dropped());
        }
    }

    @Test
    void targetDyingKeepsTheTotal() throws Exception {
        try (World w = new World()) {
            w.open();
            click(w.a, 1, 9, 0, 0);   // 32개를 커서에
            w.settle();
            w.on(w.b, () -> w.target.setHealth(0));
            w.settle();
            click(w.a, 1, 0, 0, 1);
            click(w.a, 1, 10, 0, 1);
            w.settle();
            assertEquals(DIAMONDS, w.held(w.a, w.viewer) + w.held(w.b, w.target) + w.dropped());
        }
    }

    @Test
    void targetQuittingCannotBeEditedAnymore() throws Exception {
        try (World w = new World()) {
            w.open();
            click(w.a, 1, 9, 0, 0);   // 32개를 커서에
            w.settle();
            w.b.close();
            w.server.tick(10);
            click(w.a, 1, 0, 0, 1);   // 나간 사람의 64개를 빠른 이동 — 되면 안 된다
            click(w.a, 1, 10, 0, 0);
            w.settle();
            assertEquals(32, w.held(w.a, w.viewer));
            var again = w.server.join("Target");
            w.server.tick(3);
            Player back = Compat.player(again.player());
            assertEquals(DIAMONDS - 32, w.held(again, back), "나간 사람의 저장본에는 나머지가 그대로");
        }
    }
}
