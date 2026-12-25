// 플레이어 저장 파일 다리의 서버 구현(docs/compat/offline-players-2026-12-22.md) — 손 다리 클래스(어댑터 경계 허용 목록에 이름으로).
package org.domi.furnace.server.port;

import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.internal.port.PlayerFilePort;
import org.domi.furnace.api.internal.port.PortRefused;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.server.ServerCore;
import org.domi.furnace.server.entity.EnderChestInventory;
import org.domi.furnace.server.entity.PlayerData;
import org.domi.furnace.server.entity.PlayerFileGate;
import org.domi.furnace.server.entity.PlayerInventory;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.menu.PluginWindowGate;
import org.domi.furnace.server.plugin.ApiConvert;
import org.domi.furnace.server.plugin.ApiNbt;
import org.domi.furnace.server.plugin.PlayerHandle;
import org.domi.furnace.server.plugin.PluginHost;

/**
 * {@link PlayerFilePort} 서버 구현. 파일은 접속·퇴장 저장과 같은 직렬 실행기({@link PlayerData#io})에서 읽고 쓰므로 앞서 넣은 저장 뒤에 온다.
 * 자리 규칙은 {@link PlayerFileGate} 가, 저장 꼴과 읽는 규칙은 접속 처리와 같은 {@link PlayerData} 가 가진다.
 */
public final class PlayerFiles implements PlayerFilePort {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(PlayerFiles.class);

    /** 퇴장 저장·파일 일을 기다리는 한도. 퇴장 저장 자신의 한도(5초) 보다 길다. */
    private static final long WAIT_MS = 8_000L;

    public PlayerFiles() {}

    private static ServerCore core() {
        if (org.domi.furnace.api.Furnace.server() instanceof PluginHost h) return h.core();
        throw new PortRefused("PlayerDataStorage", "the running server is not a Furnace server");
    }

    private static Path worldDir() { return core().world().worldDir(); }

    private static org.domi.furnace.server.entity.Player detached(Player handle, String what) {
        if (handle instanceof PlayerHandle ph && ph.handle().isDetached()) return ph.handle();
        throw new PortRefused(what, "the player is connected - only a player object that is not in a world mirrors the save file");
    }

    private static org.domi.furnace.server.entity.Player serverPlayer(Player handle, String what) {
        if (handle instanceof PlayerHandle ph) return ph.handle();
        throw new PortRefused(what, "not a player of this server");
    }

    @Override
    public java.io.File playerDir() { return worldDir().resolve("playerdata").toFile(); }

    // ------------------------------------------------------------------ 자리

    private static Hold hold(PlayerFileGate.Hold h) { return h == null ? null : h::release; }

    @Override
    public Hold watch(UUID id) { return hold(PlayerFileGate.watch(id)); }

    @Override
    public Hold watchName(String name) { return hold(PlayerFileGate.watchName(name)); }

    @Override
    public Hold edit(UUID id, Object owner) {
        Hold h = hold(PlayerFileGate.edit(id, owner));
        if (h == null) {
            throw new IllegalStateException("the save file of player " + id + " is in use (the player is logging in or another plugin thread is editing it)");
        }
        return h;
    }

    /** 플러그인 구간이 다른 창의 일을 기다리는 한도. 클릭 하나는 이보다 훨씬 짧다. */
    private static final long WINDOWS_WAIT_MS = 1_000L;

    @Override
    public Hold windows() {
        if (!PluginWindowGate.enter(WINDOWS_WAIT_MS)) return null;
        return new Hold() {
            private boolean released;

            @Override
            public void release() {
                if (released) return;
                released = true;
                PluginWindowGate.leave();
            }
        };
    }

    // ------------------------------------------------------------------ 파일

    private static <T> T onFileThread(UUID id, Supplier<T> task) {
        if (!PlayerData.awaitQuitSave(worldDir(), id, WAIT_MS)) {
            throw new IllegalStateException("the save of player " + id + " who just quit did not finish in time");
        }
        CompletableFuture<T> f;
        try {
            f = CompletableFuture.supplyAsync(task, PlayerData.io());
        } catch (RejectedExecutionException closing) {   // 서버 종료 중 — 이 스레드에서(파일 잠금은 PlayerData 가 쥔다)
            return task.get();
        }
        try {
            return f.get(WAIT_MS, TimeUnit.MILLISECONDS);
        } catch (ExecutionException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (TimeoutException e) {
            // 아직 시작하지 않은 일이면 거둔다 — 예외를 받은 플러그인 뒤에서 뒤늦게 쓰지 않게
            f.cancel(false);
            throw new IllegalStateException("the player save file task for " + id + " did not finish in time", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    @Override
    public NbtCompound read(UUID id) {
        Path dir = worldDir();
        try {
            var root = onFileThread(id, () -> PlayerData.readRoot(dir, id));
            return root == null ? null : ApiNbt.toApi(root);
        } catch (java.io.UncheckedIOException unreadable) {   // Paper: 경고 뒤 빈 값(깨진 파일 자체는 PlayerData 가 이미 알렸다)
            LOG.warn(Lang.t("playerdata.both-unreadable", id));
            return null;
        }
    }

    @Override
    public void write(UUID id, UnaryOperator<NbtCompound> edit) {
        Path dir = worldDir();
        onFileThread(id, () -> {
            PlayerData.writePluginRoot(dir, id, now -> {
                NbtCompound next = edit.apply(now == null ? null : ApiNbt.toApi(now));
                return next == null ? null : ApiNbt.toServer(next);
            });
            return null;
        });
    }

    // ------------------------------------------------------------------ 월드 밖 플레이어의 상태

    @Override
    public void loadEntity(Player handle, NbtCompound tag) {
        var p = detached(handle, "Entity#load");
        var root = ApiNbt.toServer(tag);
        double[] pos = {p.x(), p.y(), p.z()};
        float yaw = 0.0F, pitch = 0.0F;
        if (root.tags().get("Pos") instanceof org.domi.furnace.server.net.io.nbt.NbtList l && l.size() == 3) {
            for (int i = 0; i < 3; i++) if (l.get(i) instanceof Number n) pos[i] = n.doubleValue();
        }
        if (root.tags().get("Rotation") instanceof org.domi.furnace.server.net.io.nbt.NbtList l && l.size() == 2
                && l.get(0) instanceof Number y && l.get(1) instanceof Number x) {
            yaw = y.floatValue();
            pitch = x.floatValue();
        }
        p.moveDetached(Math.clamp(pos[0], -3.0000512E7, 3.0000512E7), Math.clamp(pos[1], -2.0E7, 2.0E7), Math.clamp(pos[2], -3.0000512E7, 3.0000512E7), yaw, pitch);
        // Paper Entity.load 의 "Reset world": 저장된 월드로. 지금 없는 월드면 그대로 둔다(저장은 달라진 키만 써 파일의 차원이 남는다)
        if (root.tags().get("Dimension") instanceof String d && core().world(d) != null) p.dimension(d);
        p.loadTags(root);
        p.mergePersistentData(root);
        p.loadFire(root);
        p.loadMotion(root);
    }

    @Override
    public void loadAdditional(Player handle, NbtCompound tag) {
        var p = detached(handle, "Player#readAdditionalSaveData");
        var root = ApiNbt.toServer(tag);
        p.loadAttributes(root);   // 바닐라 순서: attributes → active_effects → Health
        p.vitals().load(root);
        p.loadSleepTimer(root);
        if (root.tags().get("recipeBook") instanceof org.domi.furnace.server.net.io.nbt.NbtCompound book) p.recipeBook().merge(book, core().recipes());
        p.loadEnteredNether(root);
        p.seenCredits = root.getBoolean("seenCredits");
        p.loadShoulders(root);
    }

    @Override
    public void loadExtraData(Player handle, NbtCompound tag) { serverPlayer(handle, "CraftPlayer#readExtraData").loadPlayHistory(ApiNbt.toServer(tag)); }

    @Override
    public void loadGameTypes(Player handle, NbtCompound tag) {
        var c = core();
        var forced = c.forcedGameMode();
        detached(handle, "ServerPlayer#loadGameTypes").vitals().loadGameTypes(ApiNbt.toServer(tag), forced != null ? forced : c.defaultGameMode(), forced != null);
    }

    @Override
    public void setDimension(Player handle, String dimension) { detached(handle, "ServerPlayer#setLevel").dimension(dimension); }

    @Override
    public Items readItems(NbtCompound tag) {
        var root = ApiNbt.toServer(tag);
        var registry = core().world().itemRegistry();
        var window = PlayerData.inventoryOf(root);
        ItemStack[] inv = new ItemStack[41];
        for (int i = 0; i < inv.length; i++) inv[i] = ApiConvert.item(window[windowSlot(i)], registry);
        var chest = PlayerData.enderItemsFromNbt(root, EnderChestInventory.SIZE);
        ItemStack[] ender = new ItemStack[chest.length];
        for (int i = 0; i < ender.length; i++) ender[i] = ApiConvert.item(chest[i], registry);
        int selected = root.getIntOr0("SelectedItemSlot");
        return new Items(inv, ender, selected >= 0 && selected < 9 ? selected : 0);
    }

    /** 바닐라 인벤토리 번호(0..40) → 창 칸. */
    private static int windowSlot(int i) { return i < 9 ? 36 + i : i < 36 ? i : i < 40 ? 8 - (i - 36) : 45; }

    @Override
    public NbtCompound save(Player handle, Items items) {
        var p = detached(handle, "Player#addAdditionalSaveData");
        var window = new org.domi.furnace.server.entity.ItemStack[PlayerInventory.SIZE];
        for (int i = 0; i < items.inventory().length; i++) window[windowSlot(i)] = ApiConvert.item(items.inventory()[i]);
        var ender = new org.domi.furnace.server.entity.ItemStack[items.enderChest().length];
        for (int i = 0; i < ender.length; i++) ender[i] = ApiConvert.item(items.enderChest()[i]);
        return ApiNbt.toApi(PlayerData.detachedNbt(p, window, ender, items.selected()));
    }

    @Override
    public NbtCompound extraData(Player handle) {
        var p = serverPlayer(handle, "CraftPlayer#setExtraData");
        var out = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        p.savePlayHistory(out);
        if (p.isDetached() && out.tags().get("Paper") instanceof org.domi.furnace.server.net.io.nbt.NbtCompound paper) paper.tags().remove("LastLogin");
        return ApiNbt.toApi(out);
    }
}
