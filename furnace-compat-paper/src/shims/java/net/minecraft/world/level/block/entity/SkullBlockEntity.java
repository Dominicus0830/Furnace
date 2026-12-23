// 생성 조각 — tools/compat/gen-nms-block-entities.py 로 만든다(손으로 고치지 않는다).
package net.minecraft.world.level.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 바닐라 SkullBlockEntity(Mojang 이름 shim, N2b-6) — 블록 엔티티 종류 {@code minecraft:skull}. 종류별 필드·메서드는 두지 않았고
 * 플러그인이 종류별 클래스로 가르는 {@code instanceof} 와 형변환이 돌게 하는 계층 자리다(저장은 {@link BlockEntity} 가 서버의 NBT 로 한다).
 */
class SkullBlockEntity {

    public SkullBlockEntity(BlockPos pos, BlockState state) { this(BlockEntityType.furnaceOf("minecraft:skull"), pos, state); }

    /** 하위 종류가 쓴다(바닐라는 SkullBlockEntity 이 종류를 받는 생성자를 둔다). */
    protected SkullBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /**
     * Paper fetchProfileById: Paper 의 세션 서비스 갈래는 그 클래스의 객체가 있을 때만 돈다. Furnace 의 세션 서비스는 authlib 인터페이스라 다른 갈래 —
     * 프로필 일꾼에서 세션 서버에 묻는다(조회 이벤트는 서버가 부른다).
     */
    static java.util.concurrent.CompletableFuture<java.util.Optional<com.mojang.authlib.GameProfile>> fetchProfileById(
            com.mojang.datafixers.util.Pair<java.util.UUID, com.mojang.authlib.GameProfile> key, net.minecraft.server.Services services,
            java.util.function.BooleanSupplier uncached) {
        return java.util.concurrent.CompletableFuture.supplyAsync(() -> uncached.getAsBoolean() ? java.util.Optional.empty()
                : java.util.Optional.ofNullable(services.sessionService().fetchProfile(key.getFirst(), true))
                        .map(com.mojang.authlib.yggdrasil.ProfileResult::profile), net.minecraft.Util.PROFILE_EXECUTOR);
    }
}
