package org.domi.furnace.compat.nms;

import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** 청크 생성 단계 레지스트리 shim: {@link ChunkStatus#getStatusList()} 순서 그대로, 기본값 minecraft:empty(바닐라 DefaultedMappedRegistry). */
public final class NmsChunkStatuses {

    private NmsChunkStatuses() {}

    private static final NmsDefaultedRegistry<ChunkStatus> REGISTRY = build();

    public static DefaultedRegistry<ChunkStatus> registry() { return REGISTRY; }

    private static NmsDefaultedRegistry<ChunkStatus> build() {
        NmsDefaultedRegistry<ChunkStatus> r = new NmsDefaultedRegistry<>(Registries.CHUNK_STATUS, ResourceLocation.withDefaultNamespace("empty"));
        // 값(ChunkStatus 초기화)은 처음 읽을 때 — 그 초기화가 BuiltInRegistries 필드를 읽어도 비어 있지 않게
        r.fillOnFirstRead(reg -> {
            for (ChunkStatus s : ChunkStatus.getStatusList()) reg.add(ResourceLocation.parse(s.getName()), s);
        });
        return r;
    }
}
