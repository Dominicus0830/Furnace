package org.domi.furnace.compat.nms;

import com.destroystokyo.paper.loottable.NmsLinkedLootableData;
import com.destroystokyo.paper.loottable.PaperContainerEntityLootableInventory;
import com.destroystokyo.paper.loottable.PaperLootableInventoryData;
import com.destroystokyo.paper.loottable.PaperTileEntityLootableInventory;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnLootable;
import org.domi.furnace.compat.paper.CompatLoot;

/**
 * 필드 리다이렉트 대상(명세 {@code lootableData =>} 줄, 2026-12-22): {@code RandomizableContainerBlockEntity}·{@code AbstractMinecartContainer}·{@code ChestBoat} 의
 * {@code lootableData}(final). 바닐라는 생성자에서 한 번 만든 같은 객체를 늘 주므로 블록 엔티티(약한 맵)·엔티티(자기 칸)마다 보기({@link NmsLinkedLootableData}) 하나를
 * 만들어 둔다. 월드에 있으면 서버 용기의 다시 채우기 기록에 묶인다.
 */
public final class NmsLootables {

    private NmsLootables() {}

    private static final Map<BlockEntity, PaperLootableInventoryData> BLOCKS = Collections.synchronizedMap(new WeakHashMap<>());

    public static PaperLootableInventoryData blockEntity(BlockEntity self) {
        return BLOCKS.computeIfAbsent(self, be -> {
            java.lang.ref.WeakReference<BlockEntity> ref = new java.lang.ref.WeakReference<>(be);
            var lootable = new PaperTileEntityLootableInventory(() -> (RandomizableContainerBlockEntity) ref.get());
            return new NmsLinkedLootableData(lootable, () -> ref.get() != null && ref.get().furnaceViewChunk() != null, (what, op) -> edit(ref.get(), what, op));
        });
    }

    private static Object edit(BlockEntity b, String what, OnLootable op) {
        if (b == null || b.furnaceViewChunk() == null) throw new UnsupportedNmsCall(what, "the container is not in a world");
        return b.furnaceViewChunk().furnaceBlockEntityLootable(b, what, op);
    }

    /** Bukkit {@code LootableInventory} 가 보는 놓인 블록 용기의 기록 — 서버 값을 바로 읽고 쓴다. */
    public static CompatLoot.Data liveData(BlockEntity be) {
        return new CompatLoot.Data() {
            private Object call(String op, String key, Object value, UUID player) { return edit(be, "LootableInventory#" + op, new OnLootable(op, key, value, player)); }

            public long lastFill() { return (Long) call("get", "lastFill", null, null); }

            public long nextRefill() { return (Long) call("get", "nextRefill", null, null); }

            public long setNextRefill(long at) {
                long previous = nextRefill();
                call("set", "nextRefill", at, null);
                return previous;
            }

            public Long lastLooted(UUID player) { return (Long) call("lastLooted", null, null, player); }

            public void setLooted(UUID player, boolean looted) { call("setLooted", null, looted, player); }
        };
    }

    /**
     * Paper {@code Entity.lootableData}(1.20.1 은 모든 엔티티의 칸이고 상자류만 채운다 — 나머지는 null).
     * 엔티티는 월드에 들어가며 해시가 바뀌므로(떨어진 것은 신원, 들어간 것은 UUID) 맵이 아니라 엔티티 자신의 칸에 둔다.
     */
    public static PaperLootableInventoryData entity(Entity self) {
        if (!(self instanceof ContainerEntity)) return null;
        return (PaperLootableInventoryData) self.furnaceLootableView(e -> {
            java.lang.ref.WeakReference<Entity> ref = new java.lang.ref.WeakReference<>(e);
            return new NmsLinkedLootableData(new PaperContainerEntityLootableInventory((ContainerEntity) e), () -> ref.get() != null && !ref.get().furnaceCommandBlockDetached(), (what, op) -> {
                Entity x = ref.get();
                if (x == null || x.furnaceCommandBlockDetached()) throw new UnsupportedNmsCall(what, "the container is not in a world");
                return x.furnaceLootableEdit(what, op);
            });
        });
    }

    /**
     * {@code lootableData} 쓰기: 바닐라에서는 상자류의 생성자만 새 기록을 넣는다. 보기는 엔티티마다 하나로 정해져 있으니 넣은 기록의 내용만 옮긴다.
     */
    public static void entity(Entity self, PaperLootableInventoryData value) {
        PaperLootableInventoryData view = entity(self);
        if (value == view) return;
        if (view == null || value == null) throw new UnsupportedNmsCall("Entity#lootableData", "only container entities keep loot data, and it cannot be cleared");
        var tag = new net.minecraft.nbt.CompoundTag();
        value.saveNbt(tag);
        view.loadNbt(tag);
    }
}
