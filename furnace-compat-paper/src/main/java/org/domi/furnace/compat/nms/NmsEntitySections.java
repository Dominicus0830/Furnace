package org.domi.furnace.compat.nms;

import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * 엔티티의 moonrise 값 읽기(2026-12-22, {@code Entity#moonrise$getTrackedEntity} 등 — 1.21 Paper 에서 플러그인이 추적기를 얻는 길).
 * 월드 밖 엔티티는 Paper 처음 값(추적기 없음·칸 {@link Integer#MIN_VALUE}).
 */
public final class NmsEntitySections {

    private NmsEntitySections() {}

    public static ChunkMap.TrackedEntity trackedEntity(Entity self) {
        return !self.furnaceInWorld() || !(self.level() instanceof ServerLevel level) ? null : level.getChunkSource().chunkMap.entityMap.get(self.getId());
    }

    public static int sectionX(Entity self) { return !self.furnaceInWorld() ? Integer.MIN_VALUE : SectionPos.blockToSectionCoord(self.getBlockX()); }

    public static int sectionY(Entity self) { return !self.furnaceInWorld() ? Integer.MIN_VALUE : SectionPos.blockToSectionCoord(self.getBlockY()); }

    public static int sectionZ(Entity self) { return !self.furnaceInWorld() ? Integer.MIN_VALUE : SectionPos.blockToSectionCoord(self.getBlockZ()); }

    /** 지금 선 청크의 단계(바닐라 티켓 값). Paper 는 청크 시스템이 단계가 바뀔 때마다 엔티티에 적어 두는 값이라, 읽을 때 청크에 물어도 같다. 월드 밖이면 null. */
    public static net.minecraft.server.level.FullChunkStatus chunkStatus(Entity self) {
        if (!self.furnaceInWorld() || !(self.level() instanceof ServerLevel level)) return null;
        var chunk = level.getChunkSource().getChunkNow(self.getBlockX() >> 4, self.getBlockZ() >> 4);
        return chunk == null ? null : chunk.getFullStatus();
    }

    /** 청크 시스템이 엔티티의 단계를 바꾸는 바로 그 순간에만 참이다. 여기서는 그 일을 서버가 한 번에 끝내 플러그인이 중간을 볼 수 없으니 늘 거짓. */
    public static boolean updatingSectionStatus(Entity self) { return false; }

    /** Paper {@code moonrise$isHardCollidingUncached}: 다른 엔티티가 밟거나 부딪혀 멈추는 종류. Paper 는 만들 때 한 번 재어 둔다. */
    public static boolean isHardColliding(Entity self) {
        return self instanceof net.minecraft.world.entity.vehicle.AbstractBoat || self instanceof net.minecraft.world.entity.vehicle.AbstractMinecart
                || self instanceof net.minecraft.world.entity.monster.Shulker || CollidedWith.of(self);
    }

    /** {@code Entity#canBeCollidedWith()}: 껍데기에만 있는 메서드라(배·셜커가 재정의) 핸들로 부른다. */
    private static final class CollidedWith {
        private static final java.lang.invoke.MethodHandle CALL;
        static {
            try {
                CALL = java.lang.invoke.MethodHandles.publicLookup().findVirtual(Entity.class, "canBeCollidedWith", java.lang.invoke.MethodType.methodType(boolean.class));
            } catch (ReflectiveOperationException e) {
                throw new UnsupportedNmsCall("Entity#canBeCollidedWith", "this build has no Paper bodies for the shell classes");
            }
        }

        static boolean of(Entity self) {
            try {
                return (boolean) CALL.invokeExact(self);
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Throwable e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
