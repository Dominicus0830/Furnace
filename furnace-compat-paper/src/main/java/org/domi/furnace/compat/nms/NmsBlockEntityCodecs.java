package org.domi.furnace.compat.nms;

import com.mojang.serialization.Codec;
import java.lang.reflect.Field;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.LockCode;
import net.minecraft.world.level.block.entity.vault.VaultConfig;
import net.minecraft.world.level.gameevent.vibrations.VibrationInfo;
import net.minecraft.world.level.gameevent.vibrations.VibrationSelector;
import org.domi.furnace.api.nbt.NbtCompound;

/** 금고 설정·진동의 Paper 코덱 변환(2026-12-22). DataFixerUpper 타입을 직접 쓰므로 {@link NmsBlockEntityParts} 에서 떼어 놓았다({@link NmsTrialCodecs} 와 같은 까닭). */
final class NmsBlockEntityCodecs {

    private NmsBlockEntityCodecs() {}

    /** 진동의 게임 이벤트·금고의 아이템 구성요소 코덱은 레지스트리를 아는 연산으로만 돈다(바닐라 loadAdditional 의 createSerializationContext 와 같다). */
    private static com.mojang.serialization.DynamicOps<Tag> ops() {
        return net.minecraft.server.MinecraftServer.getServer().registryAccess().createSerializationContext(NbtOps.INSTANCE);
    }

    private static <T> T parse(Codec<T> codec, NbtCompound saved) {
        return codec.parse(ops(), (Tag) CompoundTag.fromFurnace(saved)).getOrThrow(m -> new IllegalStateException("server value does not parse: " + m + " in " + saved));
    }

    private static <T> NbtCompound encode(Codec<T> codec, T v) {
        return ((CompoundTag) codec.encodeStart(ops(), v).getOrThrow(m -> new IllegalArgumentException(v + " does not encode: " + m))).furnace();
    }

    /** VaultConfig.CODEC 은 패키지 전용이라 반사로 읽는다. */
    @SuppressWarnings("unchecked")
    private static final class Vault {
        static final Codec<VaultConfig> CODEC;

        static {
            try {
                Field f = VaultConfig.class.getDeclaredField("CODEC");
                f.setAccessible(true);
                CODEC = (Codec<VaultConfig>) f.get(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    static VaultConfig vaultConfig(NbtCompound saved) { return parse(Vault.CODEC, saved); }

    static NbtCompound vaultConfig(VaultConfig v) { return encode(Vault.CODEC, v); }

    static VibrationInfo vibration(NbtCompound saved) { return parse(VibrationInfo.CODEC, saved); }

    static NbtCompound vibration(VibrationInfo v) { return encode(VibrationInfo.CODEC, v); }

    static NbtCompound selector(VibrationSelector v) { return encode(VibrationSelector.CODEC, v); }

    /** 못 읽는 열쇠 조건은 잠기지 않음(바닐라 LockCode.fromTag). */
    static LockCode lock(NbtCompound saved) { return LockCode.CODEC.parse(ops(), (Tag) CompoundTag.fromFurnace(saved)).result().orElse(LockCode.NO_LOCK); }

    static NbtCompound save(LockCode v) { return encode(LockCode.CODEC, v); }
}
