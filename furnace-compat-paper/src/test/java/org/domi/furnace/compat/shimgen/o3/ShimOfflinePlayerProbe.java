package org.domi.furnace.compat.shimgen.o3;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsPlayerFiles;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.compat.thread.PrimaryThread;
import org.domi.furnace.server.entity.PlayerFileGate;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/**
 * 접속하지 않은 플레이어(docs/compat/offline-players-2026-12-22.md): 월드 밖 {@code ServerPlayer} 하위 객체 → {@code playerIo.load} → 칸 고치기 →
 * {@code playerIo.save} → 그 플레이어가 접속하면 고친 칸이 보인다. 그 사이 접속이 끼지 못한다. {@link OfflinePlayerShellTest} 가 부른다.
 */
public final class ShimOfflinePlayerProbe {
    private ShimOfflinePlayerProbe() {}

    /** 플러그인의 가짜 플레이어(InvSee++ FakeEntityPlayer 꼴). */
    public static final class FakePlayer extends ServerPlayer {
        FakePlayer(ServerLevel level, UUID id, String name) {
            super(level.getServer(), level, new GameProfile(id, name), ClientInformation.createDefault());
        }
    }

    private static final List<String> FAILURES = new ArrayList<>();
    private static FurnaceTestServer server;
    private static ServerLevel level;

    private static void eq(String what, Object want, Object got) {
        if (!Objects.equals(want, got)) FAILURES.add(what + ": expected " + want + " but was " + got);
    }

    public static List<String> run() throws Exception {
        try (var s = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start()) {
            server = s;
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer keeper = s.join("Keeper");
            s.tick(3);
            level = ((CraftWorld) Compat.player(keeper.player()).getWorld()).getHandle();
            editIsThereAtTheNextLogin();
            aLoginDuringTheSectionWaits();
            theEnderChestListIsLive();
            eq("남은 자리", 0, PlayerFileGate.liveEntries());
        }
        return FAILURES;
    }

    private static void gone(TestPlayer tp) {
        UUID id = tp.uuid();
        tp.close();
        server.tickUntil(() -> server.api().player(id) == null, "player gone");
    }

    private static UUID leaveWith(String name) {
        TestPlayer tp = server.join(name);
        server.tick(2);
        var p = Compat.player(tp.player());
        p.getInventory().setItem(3, new org.bukkit.inventory.ItemStack(Material.DIAMOND, 10));
        p.getInventory().setHelmet(new org.bukkit.inventory.ItemStack(Material.IRON_HELMET));
        p.getEnderChest().setItem(5, new org.bukkit.inventory.ItemStack(Material.EMERALD, 2));
        server.tick(2);   // Bukkit 칸 쓰기는 그 플레이어의 region 이 적용한다
        gone(tp);
        return tp.uuid();
    }

    private static FakePlayer load(UUID id, String name) {
        FakePlayer fake = new FakePlayer(level, id, name);
        eq(name + " 파일", true, NmsPlayerFiles.load(fake).isPresent());
        return fake;
    }

    private static void editIsThereAtTheNextLogin() {
        UUID id = leaveWith("Mirror");
        try (var scope = PrimaryThread.enter()) {
            eq("접속하지 않음", null, Bukkit.getPlayer(id));
            FakePlayer fake = load(id, "Mirror");
            eq("칸 3", Items.DIAMOND, fake.getInventory().getItem(3).getItem());
            eq("칸 3 개수", 10, fake.getInventory().getItem(3).getCount());
            eq("머리 칸", Items.IRON_HELMET, fake.getInventory().getItem(39).getItem());
            eq("엔더 상자", Items.EMERALD, fake.getEnderChestInventory().getItem(5).getItem());
            CraftPlayer bukkit = fake.getBukkitEntity();
            eq("이름", "Mirror", bukkit.getName());
            eq("Bukkit 칸", new org.bukkit.inventory.ItemStack(Material.DIAMOND, 10), bukkit.getInventory().getItem(3));
            bukkit.setGameMode(org.bukkit.GameMode.CREATIVE);   // Paper: 접속 처리기가 없으면 조용히 넘어간다
            fake.getInventory().setItem(3, ItemStack.EMPTY);
            fake.getInventory().setItem(20, new ItemStack(Items.GOLD_INGOT, 4));
            fake.getEnderChestInventory().setItem(5, ItemStack.EMPTY);
            NmsPlayerFiles.save(fake);
        }
        eq("파일을 비춘 객체는 접속자가 아니다", 1, server.api().onlinePlayers().size());
        TestPlayer back = server.join("Mirror");
        server.tick(2);
        var p = Compat.player(back.player());
        eq("꺼낸 아이템이 남으면 복사다", null, p.getInventory().getItem(3));
        eq("넣은 아이템", 4, p.getInventory().getItem(20) == null ? 0 : p.getInventory().getItem(20).getAmount());
        eq("건드리지 않은 칸", Material.IRON_HELMET, p.getInventory().getHelmet().getType());
        eq("엔더 상자에서 꺼냄", null, p.getEnderChest().getItem(5));
        gone(back);
    }

    /** 보는 구간이 끝날 때까지 접속이 기다렸다가, 그 구간이 쓴 파일로 들어온다. */
    private static void aLoginDuringTheSectionWaits() throws Exception {
        UUID id = leaveWith("Late");
        CompletableFuture<TestPlayer> join = new CompletableFuture<>();
        try (var scope = PrimaryThread.enter()) {
            eq("접속하지 않음", null, Bukkit.getPlayer(id));
            FakePlayer fake = load(id, "Late");
            Thread t = new Thread(() -> {
                try {
                    join.complete(server.join("Late"));
                } catch (Throwable e) {
                    join.completeExceptionally(e);
                }
            });
            t.start();
            Thread.sleep(400);
            eq("구간 안에서 본 '없다'가 뒤집히지 않는다", null, Bukkit.getPlayer(id));
            eq("접속이 기다린다", false, join.isDone());
            fake.getInventory().setItem(3, ItemStack.EMPTY);
            NmsPlayerFiles.save(fake);
        }
        TestPlayer back = join.get(20, TimeUnit.SECONDS);
        server.tick(2);
        eq("기다린 접속은 고친 파일을 본다", null, Compat.player(back.player()).getInventory().getItem(3));
        gone(back);
    }

    /** 남이 읽고 쓰는 칸 목록은 살아 있다: 목록으로 꺼내면 서버 칸에서 사라진다(사본이면 복사다). */
    private static void theEnderChestListIsLive() {
        TestPlayer tp = server.join("Ender");
        server.tick(2);
        CraftPlayer p = (CraftPlayer) Compat.player(tp.player());
        p.getEnderChest().setItem(0, new org.bukkit.inventory.ItemStack(Material.DIAMOND, 3));
        server.tick(2);
        var list = p.getHandle().getEnderChestInventory().getContents();
        eq("목록이 서버 칸을 비춘다", 3, list.get(0).getCount());
        list.set(0, ItemStack.EMPTY);
        server.tick(2);
        eq("목록으로 꺼낸 칸", null, p.getEnderChest().getItem(0));
        gone(tp);
    }
}
