// 손 조각 — getSpawner 를 손으로 얹었다(tools/compat/gen-nms-block-entities.py 는 이 파일을 덮어쓰지 않는다).
package net.minecraft.world.level.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 바닐라 SpawnerBlockEntity(Mojang 이름 shim, N2b-6) — 블록 엔티티 종류 {@code minecraft:mob_spawner}. 저장은 {@link BlockEntity} 가 서버의 NBT 로 하고,
 * {@code getSpawner()} 는 같은 보기 객체(NmsLinkedSpawner)를 늘 돌려준다 — 월드에 놓이면 서버 스포너로, 아직 월드 밖이면 자기 내용으로 돈다.
 */
class SpawnerBlockEntity {

    public SpawnerBlockEntity(BlockPos pos, BlockState state) { this(BlockEntityType.furnaceOf("minecraft:mob_spawner"), pos, state); }

    /** 하위 종류가 쓴다(바닐라는 SpawnerBlockEntity 이 종류를 받는 생성자를 둔다). */
    protected SpawnerBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /** 스포너 보기(한 번 만든다 — 바닐라 {@code spawner} 필드처럼 같은 객체). */
    private volatile net.minecraft.world.level.BaseSpawner furnaceSpawner;

    /** Paper getSpawner(): 이 블록 엔티티의 스포너에 묶인 보기. */
    public net.minecraft.world.level.BaseSpawner getSpawner() {
        var s = furnaceSpawner;
        if (s == null) {
            synchronized (this) {
                s = furnaceSpawner;
                if (s == null) furnaceSpawner = s = new org.domi.furnace.compat.nms.NmsLinkedSpawner(new org.domi.furnace.compat.nms.NmsSpawnerBlockHost(this));
            }
        }
        return s;
    }
}
