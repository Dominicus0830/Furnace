package net.minecraft.world.level.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.domi.furnace.api.internal.ChunkInternals.EntityEdit.OnSpawner;

/**
 * 바닐라 SpawnerBlockEntity(Mojang 이름 shim, 손 조각) — 블록 엔티티 종류 {@code minecraft:mob_spawner}. {@code getSpawner()} 는 블록 엔티티마다 같은 보기
 * ({@link org.domi.furnace.compat.nms.NmsLinkedSpawner}) 이고, 월드의 보기는 서버 스포너 블록 엔티티의 스포너에, 떨어진 것은 든 저장 꼴에 묶인다(설계
 * docs/compat/base-spawner-bridge-2026-12-19.md 4단계). 저장은 {@link BlockEntity} 가 서버의 NBT 로 한다.
 */
class SpawnerBlockEntity {

    /** 스포너 보기(한 번 만든다 — 바닐라 {@code spawner} 필드처럼 같은 객체). */
    private volatile net.minecraft.world.level.BaseSpawner furnaceSpawner;

    public SpawnerBlockEntity(BlockPos pos, BlockState state) { this(BlockEntityType.furnaceOf("minecraft:mob_spawner"), pos, state); }

    /** 하위 종류가 쓴다(바닐라는 SpawnerBlockEntity 이 종류를 받는 생성자를 둔다). */
    protected SpawnerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /** Paper getSpawner(): 이 블록 엔티티의 스포너 보기(늘 같은 객체). */
    public net.minecraft.world.level.BaseSpawner getSpawner() {
        var s = furnaceSpawner;
        if (s == null) {
            synchronized (this) {
                s = furnaceSpawner;
                if (s == null) furnaceSpawner = s = org.domi.furnace.compat.nms.NmsLinkedSpawner.of(() -> false, this::furnaceSpawnerEdit);
            }
        }
        return s;
    }

    /** 호환 모듈 전용: 스포너 조작 하나. 월드의 보기는 서버 블록 엔티티의 스포너가, 떨어진 것은 든 저장 꼴을 읽고 고친다. */
    public Object furnaceSpawnerEdit(String what, OnSpawner op) {
        var chunk = furnaceViewChunk();
        if (chunk != null) return chunk.furnaceBlockSpawnerOp(this, what, op);
        return org.domi.furnace.compat.nms.NmsDetachedSpawners.apply(this, what, op);
    }
}
