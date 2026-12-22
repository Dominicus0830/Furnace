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
}
