package org.domi.furnace.compat.nms;

import com.destroystokyo.paper.loottable.NmsLinkedLootableData;
import com.destroystokyo.paper.loottable.PaperLootableInventoryData;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;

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
            return new NmsLinkedLootableData(() -> ref.get() != null && ref.get().furnaceViewChunk() != null, (what, op) -> {
                BlockEntity b = ref.get();
                if (b == null || b.furnaceViewChunk() == null) throw new UnsupportedNmsCall(what, "the container is not in a world");
                return b.furnaceViewChunk().furnaceBlockEntityLootable(b, what, op);
            });
        });
    }

    /** 엔티티는 월드에 들어가며 해시가 바뀌므로(떨어진 것은 신원, 들어간 것은 UUID) 맵이 아니라 엔티티 자신의 칸에 둔다. */
    public static PaperLootableInventoryData entity(Entity self) {
        return (PaperLootableInventoryData) self.furnaceLootableView(e -> {
            java.lang.ref.WeakReference<Entity> ref = new java.lang.ref.WeakReference<>(e);
            return new NmsLinkedLootableData(() -> ref.get() != null && !ref.get().furnaceCommandBlockDetached(), (what, op) -> {
                Entity x = ref.get();
                if (x == null || x.furnaceCommandBlockDetached()) throw new UnsupportedNmsCall(what, "the container is not in a world");
                return x.furnaceLootableEdit(what, op);
            });
        });
    }
}
