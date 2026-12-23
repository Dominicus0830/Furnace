package org.domi.furnace.compat.nms;

import java.util.Optional;

/**
 * 시련 스포너 설정의 Paper 코덱 변환(2026-12-20). DataFixerUpper 타입(DynamicOps)을 직접 쓰므로 {@link NmsTrialSpawners} 에서 떼어 놓았다 —
 * 라이브러리 없이 링크되는 클래스에 DFU 참조가 섞이지 않게 한다({@link NmsSpawnCodecs} 와 같은 까닭).
 */
final class NmsTrialCodecs {
    private NmsTrialCodecs() {}

    static Optional<net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig> parseConfig(net.minecraft.nbt.Tag tag) {
        return net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).result();
    }

    /** 스포너 통째의 저장 꼴(Paper {@code saveAdditional} 과 같은 {@code codec()}). */
    static net.minecraft.nbt.Tag encodeSpawner(net.minecraft.world.level.block.entity.trialspawner.TrialSpawner spawner) {
        try {
            @SuppressWarnings("unchecked")
            var codec = (com.mojang.serialization.Codec<net.minecraft.world.level.block.entity.trialspawner.TrialSpawner>) spawner.getClass().getMethod("codec").invoke(spawner);
            return codec.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, spawner).getOrThrow();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("TrialSpawner#codec", e);
        }
    }

    static Optional<net.minecraft.nbt.Tag> encodeConfig(net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig config) {
        return net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, config).result();
    }
}
