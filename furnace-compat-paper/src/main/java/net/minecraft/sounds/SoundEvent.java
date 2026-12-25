package net.minecraft.sounds;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * 소리(Mojang 이름 shim, easy-nms E4c-1b). 바닐라 1.21.3 과 같은 레코드다: 위치 + 고정 범위, 범위가 고정이 아니면(createVariableRangeEvent) 들리는 거리는
 * 음량 1 이하 16, 그보다 크면 16 × 음량. 1.21.2 부터 equals 가 값 비교다.
 * 코덱 필드(CODEC·STREAM_CODEC 등)는 DataFixerUpper·네트워크 코덱 shim 이 없어 두지 않았다.
 */
public record SoundEvent(ResourceLocation location, Optional<Float> fixedRange) {

    public static SoundEvent createVariableRangeEvent(ResourceLocation id) { return new SoundEvent(id, Optional.empty()); }

    public static SoundEvent createFixedRangeEvent(ResourceLocation id, float fixedRange) { return new SoundEvent(id, Optional.of(fixedRange)); }

    public float getRange(float volume) { return fixedRange.orElse(volume > 1.0F ? 16.0F * volume : 16.0F); }
}
